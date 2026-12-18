package br.com.pontopedagio.app;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.annotation.NonNull;
import androidx.work.*;
import br.com.pontopedagio.core.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

/** Resumable, bounded research of public toll evidence for SP, RJ and MG. */
public final class TollResearchWorker extends Worker {
 private static final String WORK="ponto-guided-toll-research";
 private static final int BATCH=2, REQUESTS=8;
 public TollResearchWorker(@NonNull Context c,@NonNull WorkerParameters p){super(c,p);}
 private static SharedPreferences prefs(Context c){return c.getSharedPreferences("guided-toll-research-v1",Context.MODE_PRIVATE);}
 private static Constraints network(){return new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build();}
 static void request(Context c){
  var work=new OneTimeWorkRequest.Builder(TollResearchWorker.class)
   .setInputData(new Data.Builder().putString("cycle",UUID.randomUUID().toString()).putInt("index",0).build())
   .setConstraints(network()).build();
  WorkManager.getInstance(c.getApplicationContext()).enqueueUniqueWork(WORK,ExistingWorkPolicy.KEEP,work);
 }
 private static SharedPreferences findings(Context c){return c.getSharedPreferences("guided-toll-findings-v1",Context.MODE_PRIVATE);}
 private static String findingKey(String id){return TariffSourceMonitor.digest(id.getBytes(StandardCharsets.UTF_8));}
 private static List<URI> prior(Context c,String id){
  try{
   var j=new JSONObject(findings(c).getString(findingKey(id),"{}"));var a=j.optJSONArray("leads");
   var out=new ArrayList<URI>();if(a!=null)for(int i=0;i<a.length();i++){
    URI u=URI.create(a.getString(i));if(TollResearchTraining.allowed(u))out.add(u);
   }return List.copyOf(out);
  }catch(Exception ex){return List.of();}
 }
 private static void saveFinding(Context c,TollResearchTraining.Task task,TollResearchTraining.Result result,boolean revision){
  try{
   var j=new JSONObject();var t=task.toll();
   j.put("title",t.name()+" · "+t.road()+"/"+t.uf()+" km "+t.kmMeters()/1000.0);
   j.put("time",System.currentTimeMillis());j.put("outcome",result.outcome().name());
   j.put("gaps",String.join(", ",task.gaps()));j.put("revision",revision);
   var leads=new JSONArray();for(var lead:result.leads())leads.put(lead.url().toString());j.put("leads",leads);
   var attempts=new JSONArray();for(var a:result.attempts())
    attempts.put(a.strategy()+" · "+a.result()+" · "+a.url());
   j.put("attempts",attempts);
   findings(c).edit().putString(findingKey(t.id()),j.toString()).apply();
  }catch(JSONException ex){android.util.Log.w("PontoRota","Registro de pesquisa indisponível",ex);}
 }
 record Finding(String title,String detail){}
 static List<Finding> details(Context c){
  var rows=new ArrayList<JSONObject>();
  for(var value:findings(c).getAll().values())try{rows.add(new JSONObject((String)value));}catch(Exception ignored){}
  rows.sort(Comparator.comparingLong((JSONObject j)->j.optLong("time")).reversed());
  var out=new ArrayList<Finding>();
  for(var j:rows){
   var text=new StringBuilder("Resultado: ").append(j.optString("outcome"))
    .append("\nPendências: ").append(j.optString("gaps"))
    .append("\nRevisão reconhecida: ").append(j.optBoolean("revision")?"sim":"não");
   var a=j.optJSONArray("attempts");if(a!=null)for(int i=0;i<a.length();i++)text.append("\n").append(a.optString(i));
   out.add(new Finding(j.optString("title"),text.toString()));
  }
  out.add(new Finding("SP-088 · Mogi · P2A",
   "Referência revisada da Deliberação ARTESP 815 · R$ 0,60 para o trecho da Estrada da Pedreira a Arujá.\n"+
   "Vigência 01/11/2026 a 31/10/2027. A notícia da ARTESP cita R$ 0,62.\n"+
   ArtespFreeFlowTables.MOGI_SOURCE+"\nAcessos e passagem efetiva ainda precisam de confirmação."));
  out.addAll(ArtespImageResearch.details(c));
  out.addAll(StateFreeFlowResearch.details(c));
  return List.copyOf(out);
 }
 static String status(Context c){
  var p=prefs(c);String phase=p.getString("phase","Nenhuma pesquisa orientada executada.");
  return "Pesquisa orientada SP/RJ/MG\n"+phase+"\nIndícios exigem validação. Consulte os reajustes para verificar pendências.";
 }
 @NonNull @Override public Result doWork(){
  Context c=getApplicationContext();var p=prefs(c);String cycle=getInputData().getString("cycle");int index=getInputData().getInt("index",0);
  if(cycle==null)return Result.failure();
  String key="run:"+cycle+":";
  try{
   if(p.getBoolean(key+"done",false))return Result.success();
   var repository=new NationalCatalogRepository(c);var catalog=repository.load();
   LocalDate today=LocalDate.now(ZoneId.of("America/Sao_Paulo"));
   var tasks=TollResearchTraining.tasks(catalog,today,repository.artespLocations(),repository.fundamentalProofs());
   if(!p.contains(key+"plan")){
    String plan=String.join("\n",tasks.stream().map(t->t.toll().id()).filter(id->!id.contains("\n")).toList());
    p.edit().putString(key+"plan",plan).putInt(key+"cursor",0).putInt(key+"leads",0)
     .putInt(key+"revisions",0).putInt(key+"unavailable",0).putString("phase","Preparando pesquisa.").commit();
   }
   String raw=p.getString(key+"plan","");var ids=raw.isEmpty()?List.<String>of():Arrays.asList(raw.split("\n"));
   int cursor=p.getInt(key+"cursor",0);
   if(index>cursor)throw new IOException("Etapa fora de ordem");
   if(index==cursor){
    var byId=new HashMap<String,TollResearchTraining.Task>();for(var t:tasks)byId.put(t.toll().id(),t);
    var cache=new TollResearchPageCache(c);var local=new HashMap<URI,TollResearchTraining.Page>();
    int found=0,revised=0,failed=0;String example=p.getString(key+"example","");
    int end=Math.min(index+BATCH,ids.size());
    com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(c);
    for(int i=index;i<end;i++){
     var task=byId.get(ids.get(i));if(task==null)continue;
     var candidates=new ArrayList<TariffRevisionLedger.Revision>();
     var practice=new ResearchPracticeMemory(new File(c.getFilesDir(),"research-practice-v1").toPath());
     var episodes=new InvestigationMemory(new File(c.getFilesDir(),"investigation-memory-v1").toPath(),java.time.Clock.systemUTC());
     var suggestions=new LinkedHashSet<URI>(episodes.suggest(task));suggestions.addAll(prior(c,task.toll().id()));
     var focus=AgentPedagogy.focus(task.gaps());
     Map<TollResearchTraining.Strategy,Integer> ranks;
     try{ranks=practice.ranks(focus);}catch(IOException e){ranks=Map.of();}
     var result=TollResearchTraining.search(task,url->{
      var page=local.get(url);if(page==null)page=cache.read(url);
      if(page==null){page=download(url);cache.write(page);}
      local.put(url,page);return page;
     },(target,page)->{
      URI url=page.url();String uf=target.toll().uf();
      if(!(uf.equals("RJ")||uf.equals("MG")))return;
      if(StateTariffControls.allowed(uf,url)){
       StateTariffControls.parse(uf,url,page.text(),page.observed()).ifPresent(h->new StateControlStore(c).save(h));
       StateTariffControls.release(uf,url,page.text(),page.observed()).ifPresent(r->new StateControlStore(c).save(r));
      }
      if(!StateTariffReader.allowed(url))return;
      var state=StateTariffReader.State.valueOf(uf);
      for(var r:StateTariffReader.parse(state,url,page.bytes(),page.text(),page.observed(),catalog))
       if(r.identity().equals(TariffRevisionLedger.Identity.of(target.toll())))candidates.add(r);
     },REQUESTS,List.copyOf(suggestions),ranks,episodes.cautions(task));
     if(!result.leads().isEmpty()){
      found++;var lead=result.leads().get(0);example=task.toll().road()+" / "+task.toll().uf()+" · "+lead.url();
     }
     if(result.attempts().stream().anyMatch(a->a.result().equals("indisponível")))failed++;
     // Only existing state readers may produce revisions, and competing acts are reconciled together.
     var batch=StateTariffReader.consolidate(candidates);
     boolean accepted=false,storeConflict=false;
     if(!batch.pending()&&!batch.revisions().isEmpty()){
      storeConflict=new TariffWatchStore(c).addState(batch);
      if(!storeConflict){revised++;accepted=true;}
     }
     if(accepted){
      var sources=new HashSet<URI>();for(var revision:batch.revisions())sources.add(revision.source());
      UUID event=UUID.nameUUIDFromBytes((cycle+"|"+task.toll().id()).getBytes(StandardCharsets.UTF_8));
      try{practice.observe(event,focus,result,sources);}catch(IOException e){android.util.Log.w("PontoRota","Memória de pesquisa indisponível",e);}
     }
     var verdict=accepted?InvestigationMemory.Verdict.ACCEPTED:
      (batch.pending()||storeConflict)?InvestigationMemory.Verdict.CONFLICT:
      result.outcome()==TollResearchTraining.Outcome.SOURCE_UNAVAILABLE?InvestigationMemory.Verdict.UNAVAILABLE:
      result.outcome()==TollResearchTraining.Outcome.NO_MATCH?InvestigationMemory.Verdict.NO_MATCH:InvestigationMemory.Verdict.PENDING;
     var acceptedSources=new HashSet<URI>();if(accepted)for(var revision:batch.revisions())acceptedSources.add(revision.source());
     UUID traceId=UUID.nameUUIDFromBytes((cycle+"|trace|"+task.toll().id()).getBytes(StandardCharsets.UTF_8));
     try{episodes.remember(episodes.capture(traceId,task,result,verdict,acceptedSources));}
     catch(IOException|RuntimeException e){android.util.Log.w("PontoRota","Traço de pesquisa indisponível",e);}
     saveFinding(c,task,result,accepted);
    }
    int totalFound=p.getInt(key+"leads",0)+found,totalRevised=p.getInt(key+"revisions",0)+revised;
    int totalFailed=p.getInt(key+"unavailable",0)+failed;
    p.edit().putInt(key+"cursor",end).putInt(key+"leads",totalFound).putInt(key+"revisions",totalRevised)
     .putInt(key+"unavailable",totalFailed).putString(key+"example",example)
     .putString("phase",end+"/"+ids.size()+" registros pesquisados · "+totalFound+" com indícios · "+
      totalRevised+" com revisão reconhecida · "+totalFailed+" com fontes indisponíveis."+
      (example.isEmpty()?"":"\nÚltimo indício "+example)).commit();
    cursor=end;
   }
   if(cursor<ids.size()){
    var next=new OneTimeWorkRequest.Builder(TollResearchWorker.class)
     .setInputData(new Data.Builder().putString("cycle",cycle).putInt("index",cursor).build())
     .setConstraints(network()).build();
    WorkManager.getInstance(c).enqueueUniqueWork(WORK,ExistingWorkPolicy.APPEND_OR_REPLACE,next).getResult().get();
   }else{
    p.edit().putBoolean(key+"done",true).putString("phase",p.getString("phase","")+
     "\nPesquisa encerrada. Os registros sem comprovação continuam pendentes.")
     .remove(key+"plan").commit();
   }
   return Result.success();
  }catch(Exception e){
   android.util.Log.w("PontoRota","Pesquisa orientada interrompida",e);
   return Result.retry();
  }
 }
 private static TollResearchTraining.Page download(URI url)throws IOException{
  if(!TollResearchTraining.allowed(url))throw new IOException("Fonte não autorizada");
  var c=(HttpsURLConnection)url.toURL().openConnection();
  c.setInstanceFollowRedirects(false);c.setConnectTimeout(8000);c.setReadTimeout(12000);
  c.setRequestProperty("User-Agent","PontoRota-PublicResearch/1.0");
  byte[] bytes;
  try{
   if(c.getResponseCode()!=200)throw new IOException("HTTP "+c.getResponseCode());
   try(var in=c.getInputStream();var out=new ByteArrayOutputStream()){
    byte[] b=new byte[8192];int n;long start=System.nanoTime();while((n=in.read(b))!=-1){
     if(out.size()+n>2_000_000||System.nanoTime()-start>15_000_000_000L)throw new IOException("Limite da fonte");out.write(b,0,n);
    }bytes=out.toByteArray();
   }
  }finally{c.disconnect();}
  if(bytes.length==0)throw new IOException("Fonte vazia");
  boolean pdf=bytes.length>=5&&new String(bytes,0,5,StandardCharsets.US_ASCII).equals("%PDF-");
  String text;
  if(pdf){
   try(var doc=com.tom_roush.pdfbox.pdmodel.PDDocument.load(bytes)){
    if(doc.getNumberOfPages()>30)throw new IOException("PDF extenso");
    var stripper=new com.tom_roush.pdfbox.text.PDFTextStripper();stripper.setSortByPosition(true);text=stripper.getText(doc);
   }
  }else{
   text=new String(bytes,StandardCharsets.UTF_8);
  }
  if(text.isBlank()||text.length()>2_000_000)throw new IOException("Texto indisponível");
  return new TollResearchTraining.Page(url,text,!pdf,bytes,Instant.now());
 }
}
