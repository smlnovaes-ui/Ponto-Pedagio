package br.com.pontopedagio.app;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.annotation.NonNull;
import androidx.work.*;
import br.com.pontopedagio.core.*;
import java.net.URI;
import java.time.*;
import java.util.*;

/** One publication per task keeps gazette checks resumable on Android. */
public final class ArtespWatchWorker extends Worker {
 public ArtespWatchWorker(@NonNull Context context,@NonNull WorkerParameters params){super(context,params);}
 @NonNull @Override public Result doWork(){
  Context ctx=getApplicationContext();var prefs=TariffWatchStore.prefs(ctx);
  String cycle=getInputData().getString("cycle");if(cycle==null)cycle=UUID.randomUUID().toString();
  String run=getInputData().getString("run");
  int index=getInputData().getInt("index",-1);String plan="artesp-plan:"+cycle;
  try{
   if(index==-1){
    var search=ArtespPublicationReader.discover(LocalDate.now(ZoneId.of("America/Sao_Paulo")));
    var docs=new LinkedHashSet<String>();search.documents().forEach(u->docs.add(u.toString()));
    var terms=ArtespPublicationReader.concessionSearchTerms(new NationalCatalogRepository(ctx).load());
    prefs.edit().putString(plan+":docs",String.join("\n",docs))
     .putString(plan+":terms",String.join("\n",terms))
     .putBoolean(plan+":pending",search.truncated()||terms.isEmpty()).commit();
    enqueue(ctx,cycle,run,terms.isEmpty()?0:-2);return Result.success();
   }
   if(index<=-2){
    String termData=prefs.getString(plan+":terms","");
    var terms=termData.isBlank()?List.<String>of():Arrays.asList(termData.split("\n"));
    int termIndex=-index-2;
    if(termIndex>=terms.size()){enqueue(ctx,cycle,run,0);return Result.success();}
    var docs=new LinkedHashSet<String>();
    String old=prefs.getString(plan+":docs","");
    if(!old.isBlank())docs.addAll(Arrays.asList(old.split("\n")));
    try{
     var found=ArtespPublicationReader.discoverConcession(LocalDate.now(ZoneId.of("America/Sao_Paulo")),terms.get(termIndex));
     found.documents().forEach(u->docs.add(u.toString()));
     if(found.truncated())prefs.edit().putBoolean(plan+":pending",true).commit();
    }catch(Exception ex){
     prefs.edit().putBoolean(plan+":pending",true).commit();
     android.util.Log.w("PontoRota","Pesquisa da concessão pendente",ex);
    }
    if(docs.size()>160)prefs.edit().putBoolean(plan+":pending",true).commit();
    prefs.edit().putString(plan+":docs",String.join("\n",docs.stream().limit(160).toList())).commit();
    enqueue(ctx,cycle,run,termIndex+1<terms.size()?index-1:0);return Result.success();
   }
   String raw=prefs.getString(plan+":docs","");var docs=raw.isBlank()?List.<String>of():Arrays.asList(raw.split("\n"));
   if(index>=docs.size()){TariffCheckRuns.finish(ctx,run,TariffCheckRuns.SP,true);return Result.success();}
   try{
    var catalog=new NationalCatalogRepository(ctx).load();
    var source=URI.create(docs.get(index));
    var document=ArtespPublicationReader.fetchDocument(source,catalog);
    try{ArtespImageResearch.inspect(ctx,source,document.bytes(),catalog);}
    catch(Exception e){prefs.edit().putBoolean(plan+":pending",true).commit();
     android.util.Log.w("PontoRota","Pesquisa das imagens pendente",e);}
    StateTariffControls.parse("SP",source,document.text(),Instant.now()).ifPresent(h->new StateControlStore(ctx).save(h));
    StateTariffControls.release("SP",source,document.text(),Instant.now()).ifPresent(r->new StateControlStore(ctx).save(r));
    var result=document.result();
    if(result.isPresent()){
     var r=result.get();
     prefs.edit().putString(plan+":doc:"+index,TariffRevisionLedger.encode(r.revisions()))
      .putInt(plan+":number:"+index,r.number()).putInt(plan+":corrects:"+index,r.corrects()==null?0:r.corrects()).commit();
    }else prefs.edit().putBoolean(plan+":pending",true).commit();
   }catch(Exception e){
    prefs.edit().putBoolean(plan+":pending",true).commit();
    android.util.Log.w("PontoRota","Publicação ARTESP pendente",e);
   }
   if(index+1<docs.size()){enqueue(ctx,cycle,run,index+1);return Result.success();}
   var results=new ArrayList<ArtespPublicationReader.Result>();
   for(int i=0;i<docs.size();i++){
    String encoded=prefs.getString(plan+":doc:"+i,null);if(encoded==null)continue;
    var revisions=TariffRevisionLedger.decode(encoded);if(revisions.isEmpty())continue;
    var first=revisions.get(0);int corrects=prefs.getInt(plan+":corrects:"+i,0);
    results.add(new ArtespPublicationReader.Result(first.source(),prefs.getInt(plan+":number:"+i,0),
     corrects==0?null:Integer.valueOf(corrects),first.from(),first.sha256(),first.observed(),revisions));
   }
   var catalog=new NationalCatalogRepository(ctx).load();
   var batch=ArtespPublicationReader.consolidate(results,catalog);
   boolean pending=new TariffWatchStore(ctx).addState(batch);
   if(pending)prefs.edit().putBoolean(plan+":pending",true).commit();
   else ValidatedInvestigationRecorder.record(ctx,catalog,batch.revisions());
   boolean incomplete=prefs.getBoolean(plan+":pending",true);
   TariffCheckRuns.finish(ctx,run,TariffCheckRuns.SP,incomplete);
   finish(prefs,plan,docs.size(),results.size(),batch.revisions().size());
   return Result.success();
  }catch(Exception e){
   prefs.edit().putBoolean("pending:state:artesp",true)
    .putString("url:artesp","https://www.doe.sp.gov.br/").apply();
   android.util.Log.w("PontoRota","Consulta ARTESP indisponível",e);
   if(run!=null&&getRunAttemptCount()>=3){TariffCheckRuns.finish(ctx,run,TariffCheckRuns.SP,true);return Result.failure();}
   return Result.retry();
  }
 }
 private static void enqueue(Context ctx,String cycle,String run,int index)throws Exception{
  var work=new OneTimeWorkRequest.Builder(ArtespWatchWorker.class)
   .setInputData(new Data.Builder().putString("cycle",cycle).putString("run",run).putInt("index",index).build())
   .setConstraints(new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build();
  WorkManager.getInstance(ctx).enqueueUniqueWork("ponto-artesp-"+cycle+"-"+index,ExistingWorkPolicy.KEEP,work).getResult().get();
 }
 private static void finish(SharedPreferences p,String plan,int count,int matched,int applied){
  var edit=p.edit().putBoolean("pending:state:artesp",p.getBoolean(plan+":pending",true))
   .putString("url:artesp","https://www.doe.sp.gov.br/")
   .putString("artespLastCycle",Instant.now().toString()).putInt("artespDocuments",count)
   .putInt("artespMatched",matched).putInt("artespRevisions",applied)
   .remove(plan).remove(plan+":docs").remove(plan+":terms").remove(plan+":pending");
  for(int i=0;i<count;i++)edit.remove(plan+":doc:"+i).remove(plan+":number:"+i).remove(plan+":corrects:"+i);
  edit.commit();
 }
}
