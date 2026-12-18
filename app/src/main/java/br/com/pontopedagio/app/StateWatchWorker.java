package br.com.pontopedagio.app;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.annotation.NonNull;
import androidx.work.*;
import br.com.pontopedagio.core.*;
import java.net.URI;
import java.io.*;
import java.time.*;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;

/** Independent bounded checks for RJ, MG and PR. Unreadable acts remain pending. */
public final class StateWatchWorker extends Worker {
 public StateWatchWorker(@NonNull Context context,@NonNull WorkerParameters params){super(context,params);}
 @NonNull @Override public Result doWork(){
  Context ctx=getApplicationContext();var prefs=TariffWatchStore.prefs(ctx);
  String run=getInputData().getString("run");
  String stateName=getInputData().getString("state");
  if(stateName==null)return Result.failure();
  try{
   var state=StateTariffReader.State.valueOf(stateName);
   String cycle=getInputData().getString("cycle");if(cycle==null)cycle=UUID.randomUUID().toString();
   String plan="state-plan:"+cycle;int index=getInputData().getInt("index",-1);
   if(index<0){
    var docs=new LinkedHashSet<String>();boolean pending=false;int failures=0;
    if(state==StateTariffReader.State.MG){
     try{
      var notice=StateTariffControls.MG_NOTICE;
      var hold=StateTariffControls.parse("MG",notice,StateResearch.https(notice),Instant.now());
      if(hold.isPresent())new StateControlStore(ctx).save(hold.get());
      else pending=true;
     }catch(Exception ex){pending=true;failures++;}
    }
    for(String indexUrl:state.indexes){
     try{
      URI indexUri=URI.create(indexUrl);String html=StateResearch.https(indexUri);
      String indexKey=TariffSourceMonitor.digest(indexUrl.getBytes(java.nio.charset.StandardCharsets.UTF_8));
      String indexHash=TariffSourceMonitor.digest(html.getBytes(java.nio.charset.StandardCharsets.UTF_8));
      if(TariffSourceMonitor.compare(prefs.getString("state-index:"+indexKey,""),indexHash)==TariffSourceMonitor.Change.CHANGED)pending=true;
      prefs.edit().putString("state-index:"+indexKey,indexHash).commit();
      if(state==StateTariffReader.State.MG)for(URI notice:StateTariffReader.mgNotices(indexUri,html)){
       try{
        String body=StateResearch.https(notice);
        StateTariffControls.parse("MG",notice,body,Instant.now()).ifPresent(h->new StateControlStore(ctx).save(h));
        StateTariffControls.release("MG",notice,body,Instant.now()).ifPresent(r->new StateControlStore(ctx).save(r));
       }catch(Exception ex){failures++;pending=true;}
      }
      var d=StateTariffReader.discover(state,indexUri,html);
      for(var c:d.candidates())docs.add(c.url().toString());
      pending|=d.truncated();
      if(state==StateTariffReader.State.MG)for(URI detail:StateTariffReader.mgDetails(indexUri,html)){
       try{
        var nested=StateTariffReader.discover(state,detail,StateResearch.https(detail));
        for(var c:nested.candidates())docs.add(c.url().toString());
        pending|=nested.truncated();
       }catch(Exception ex){failures++;pending=true;}
      }
     }catch(Exception ex){failures++;pending=true;}
    }
    if(docs.size()>160)pending=true;
    var bounded=docs.stream().limit(160).toList();pending|=bounded.isEmpty();
    prefs.edit().putString(plan,String.join("\n",bounded)).putBoolean(plan+":pending",pending)
     .putInt(plan+":applied",0).putInt(plan+":failures",failures).commit();
    if(bounded.isEmpty()){TariffCheckRuns.finish(ctx,run,state.name(),true);finish(prefs,plan,state,0);return Result.success();}
    enqueue(ctx,state,cycle,run,0);return Result.success();
   }
   String raw=prefs.getString(plan,"");var docs=raw.isBlank()?List.<String>of():Arrays.asList(raw.split("\n"));
   if(index>=docs.size()){TariffCheckRuns.finish(ctx,run,state.name(),true);return Result.success();}
   try{
    URI source=URI.create(docs.get(index));byte[] bytes=download(source);
    String hash=TariffSourceMonitor.digest(bytes);String key=TariffSourceMonitor.digest(source.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
    String previous=prefs.getString("state-hash:"+key,"");
    boolean changed=TariffSourceMonitor.compare(previous,hash)==TariffSourceMonitor.Change.CHANGED;
    prefs.edit().putString("state-hash:"+key,hash).putString("state-url:"+key,source.toString()).commit();
    String text;
    if(source.getPath().startsWith("/operadoras/"))text=new String(bytes,java.nio.charset.StandardCharsets.UTF_8);
    else{
     com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(ctx);
     try(var pdf=com.tom_roush.pdfbox.pdmodel.PDDocument.load(bytes)){
      if(pdf.getNumberOfPages()>30)throw new IOException("Documento extenso");
      var stripper=new com.tom_roush.pdfbox.text.PDFTextStripper();stripper.setSortByPosition(true);text=stripper.getText(pdf);
     }
    }
    var control=StateTariffControls.parse(state.name(),source,text,Instant.now());
    if(control.isPresent())new StateControlStore(ctx).save(control.get());
    StateTariffControls.release(state.name(),source,text,Instant.now()).ifPresent(r->new StateControlStore(ctx).save(r));
    StateFreeFlowResearch.save(ctx,source,StateFreeFlowTables.parse(state,source,text));
    var catalog=new NationalCatalogRepository(ctx).load();
    var revisions=new ArrayList<>(StateTariffReader.parse(state,source,bytes,text,Instant.now(),catalog));
    revisions.addAll(StateStructuredTariffs.parse(state,source,bytes,text,Instant.now(),catalog));
    var combined=StateTariffReader.consolidate(revisions);
    if(combined.pending())prefs.edit().putBoolean(plan+":pending",true).commit();
    revisions=new ArrayList<>(combined.revisions());
    if(revisions.isEmpty()){
     prefs.edit().putBoolean(plan+":pending",true).commit();
    }else{
     prefs.edit().putString(plan+":doc:"+index,TariffRevisionLedger.encode(revisions)).commit();
    }
    if(changed&&revisions.isEmpty())android.util.Log.i("PontoRota","Ato estadual alterado: "+source);
   }catch(Exception ex){
    prefs.edit().putBoolean(plan+":pending",true).putInt(plan+":failures",prefs.getInt(plan+":failures",0)+1).commit();
    android.util.Log.w("PontoRota","Ato estadual pendente",ex);
   }
   if(index+1<docs.size())enqueue(ctx,state,cycle,run,index+1);
   else{
    var all=new ArrayList<TariffRevisionLedger.Revision>();
    for(int i=0;i<docs.size();i++){
     String encoded=prefs.getString(plan+":doc:"+i,null);
     if(encoded!=null)all.addAll(TariffRevisionLedger.decode(encoded));
    }
    var batch=StateTariffReader.consolidate(all);
    boolean conflict=new TariffWatchStore(ctx).addState(batch);
    if(conflict)prefs.edit().putBoolean(plan+":pending",true).commit();
    else ValidatedInvestigationRecorder.record(ctx,new NationalCatalogRepository(ctx).load(),batch.revisions());
    prefs.edit().putInt(plan+":applied",batch.revisions().size()).commit();
    boolean incomplete=prefs.getBoolean(plan+":pending",true);
    TariffCheckRuns.finish(ctx,run,state.name(),incomplete);
    finish(prefs,plan,state,docs.size());
   }
   return Result.success();
  }catch(Exception ex){
   android.util.Log.w("PontoRota","Consulta estadual interrompida",ex);
   if(run!=null&&getRunAttemptCount()>=3){TariffCheckRuns.finish(ctx,run,stateName,true);return Result.failure();}
   return Result.retry();
  }
 }
 private static byte[] download(URI source)throws IOException{
  if(!StateTariffReader.allowed(source))throw new IOException("Fonte inválida");
  var c=(HttpsURLConnection)source.toURL().openConnection();c.setInstanceFollowRedirects(false);
  c.setConnectTimeout(12000);c.setReadTimeout(20000);c.setRequestProperty("User-Agent","PontoRota/0.0.75");
  try{
   if(c.getResponseCode()!=200)throw new IOException("HTTP "+c.getResponseCode());
   try(var in=c.getInputStream();var out=new ByteArrayOutputStream()){
    byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>4_000_000)throw new IOException("Fonte extensa");out.write(b,0,n);}
    byte[] bytes=out.toByteArray();
    if(!source.getPath().startsWith("/operadoras/")&&
      (bytes.length<5||bytes[0]!='%'||bytes[1]!='P'||bytes[2]!='D'||bytes[3]!='F'))throw new IOException("PDF inválido");
    return bytes;
   }
  }finally{c.disconnect();}
 }
 private static void enqueue(Context ctx,StateTariffReader.State state,String cycle,String run,int index)throws Exception{
  var work=new OneTimeWorkRequest.Builder(StateWatchWorker.class)
   .setInputData(new Data.Builder().putString("state",state.name()).putString("cycle",cycle).putString("run",run).putInt("index",index).build())
   .setConstraints(new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build();
  WorkManager.getInstance(ctx).enqueueUniqueWork("ponto-state-"+cycle+"-"+index,ExistingWorkPolicy.KEEP,work).getResult().get();
 }
 private static void finish(SharedPreferences p,String plan,StateTariffReader.State state,int count){
  String s=state.name();
  var edit=p.edit().putBoolean("pending:state:"+s,p.getBoolean(plan+":pending",true))
   .putString("url:"+s,state.indexes.get(0)).putString("stateLast:"+s,Instant.now().toString())
   .putInt("stateDocs:"+s,count).putInt("stateApplied:"+s,p.getInt(plan+":applied",0))
   .putInt("stateFailures:"+s,p.getInt(plan+":failures",0))
   .remove(plan).remove(plan+":pending").remove(plan+":applied").remove(plan+":failures");
  for(int i=0;i<count;i++)edit.remove(plan+":doc:"+i);
  edit.commit();
 }
}
