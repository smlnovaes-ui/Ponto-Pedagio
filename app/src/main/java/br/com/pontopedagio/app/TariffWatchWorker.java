package br.com.pontopedagio.app;

import android.content.Context;
import androidx.annotation.NonNull;
import androidx.work.*;
import br.com.pontopedagio.core.*;
import java.io.*;
import java.net.*;
import java.time.*;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;

/** Bounded source checks. Only recognized, dated ANTT decisions change the ledger. */
public final class TariffWatchWorker extends Worker {
 public TariffWatchWorker(@NonNull Context context,@NonNull WorkerParameters params){super(context,params);}
 @NonNull @Override public Result doWork(){
  Context ctx=getApplicationContext();var prefs=TariffWatchStore.prefs(ctx);
  String cycle=getInputData().getString("cycle");if(cycle==null)cycle=UUID.randomUUID().toString();
  int index=getInputData().getInt("index",0);
  String run=getInputData().getString("run");
  try{
   var catalog=new NationalCatalogRepository(ctx).load();
   var available=TariffRevisionPolicies.forCatalog(catalog);
   String planKey="plan:"+cycle;
   if(index==0){
    var roots=List.<URI>of();int unresolved=-1;
    try{var discovered=TariffSourceMonitor.discoverRoots(SourceDiscovery.fetchDirectory(),catalog);
     roots=discovered.roots();unresolved=discovered.unresolved();
    }catch(Exception ignored){}
    var policies=available.stream().map(p->p.concessionRoot().toString()).toList();
    var sources=TariffSourceMonitor.sources(catalog).stream().map(URI::toString).toList();
    var states=TariffSourceMonitor.stateSeeds(catalog).stream().map(URI::toString).toList();
    prefs.edit().putString(planKey+":policies",String.join("\n",policies))
     .putString(planKey+":roots",String.join("\n",roots.stream().map(URI::toString).toList()))
     .putString(planKey+":sources",String.join("\n",sources))
     .putString(planKey+":states",String.join("\n",states))
     .putInt("sources",sources.size()).putInt("roots",roots.size()).putInt("unresolved",unresolved)
     .putInt("automaticScopes",policies.size()).putString("lastStarted",Instant.now().toString()).apply();
   }
   var policies=lines(prefs.getString(planKey+":policies",""));
   var roots=lines(prefs.getString(planKey+":roots",""));
   var sources=lines(prefs.getString(planKey+":sources",""));
   var states=lines(prefs.getString(planKey+":states",""));
   int total=policies.size()+roots.size()+states.size()+sources.size();
   int next=index;
   if(index<policies.size()){
    var policy=available.stream().filter(p->p.concessionRoot().toString().equals(policies.get(index))).findFirst();
    if(policy.isPresent())checkPolicy(ctx,policy.get(),catalog,prefs);
    next=index+1;
   }else if(index<policies.size()+roots.size()){
    checkRoot(URI.create(roots.get(index-policies.size())),prefs);next=index+1;
   }else if(index<policies.size()+roots.size()+states.size()){
    checkStateRoot(URI.create(states.get(index-policies.size()-roots.size())),prefs);next=index+1;
   }else{
    int offset=index-policies.size()-roots.size()-states.size();int end=Math.min(offset+8,sources.size());
    for(int i=offset;i<end;i++)checkSource(URI.create(sources.get(i)),prefs);
    next=policies.size()+roots.size()+states.size()+end;
   }
   if(next<total){
    var data=new Data.Builder().putString("cycle",cycle).putString("run",run).putInt("index",next).build();
    var work=new OneTimeWorkRequest.Builder(TariffWatchWorker.class).setInputData(data)
      .setConstraints(new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build();
    WorkManager.getInstance(ctx).enqueueUniqueWork("ponto-tariff-"+cycle+"-"+next,ExistingWorkPolicy.KEEP,work).getResult().get();
   }else{
    boolean pending=prefs.getInt("unresolved",-1)!=0||prefs.getAll().entrySet().stream().anyMatch(e->
     (e.getKey().startsWith("pending:policy:")||e.getKey().startsWith("pending:source:")||e.getKey().startsWith("failed:"))&&Boolean.TRUE.equals(e.getValue()));
    TariffCheckRuns.finish(ctx,run,TariffCheckRuns.FED,pending);
    prefs.edit().putString("lastCycle",Instant.now().toString()).remove(planKey+":policies")
      .remove(planKey+":roots").remove(planKey+":states").remove(planKey+":sources").commit();
   }
   return Result.success();
  }catch(Exception e){
   android.util.Log.w("PontoRota","Acompanhamento tarifário interrompido",e);
   if(run!=null&&getRunAttemptCount()>=3){TariffCheckRuns.finish(ctx,run,TariffCheckRuns.FED,true);return Result.failure();}
   return Result.retry();
  }
 }
 private static void checkStateRoot(URI uri,android.content.SharedPreferences prefs){
  String id=key(uri.toString());
  try{
   String html=StateResearch.https(uri);
   var found=StateResearch.discover(uri,html);
   for(var link:found.candidates().stream().filter(u->Objects.equals(uri.getHost(),u.getHost())&&
     java.text.Normalizer.normalize(u.getPath(),java.text.Normalizer.Form.NFD).replaceAll("\\p{M}","")
      .toLowerCase(Locale.ROOT).matches(".*(tarifa|reajuste|pedagio).*")).limit(4).toList())checkSource(link,prefs);
   prefs.edit().remove("failed:"+id).apply();
  }catch(Exception e){prefs.edit().putBoolean("failed:"+id,true).putString("url:"+id,uri.toString()).apply();}
 }
 private static List<String> lines(String text){return text.isBlank()?List.of():Arrays.asList(text.split("\n"));}
 private static void checkRoot(URI uri,android.content.SharedPreferences prefs){
  String id=key(uri.toString());
  try{
   var page=SourceDiscovery.fetchRegisteredConcession(uri);
   var link=new SourceDiscovery.Link("Concessão",uri,SourceDiscovery.Kind.CONCESSION,URI.create(SourceDiscovery.DIRECTORY),
    SourceDiscovery.ContractStatus.UNCONFIRMED);
   var sources=SourceDiscovery.sources(page,link).stream().filter(l->l.kind()==SourceDiscovery.Kind.TARIFF||
     l.kind()==SourceDiscovery.Kind.REVISIONS).toList();
   if(sources.isEmpty())throw new IOException("Fontes tarifárias não localizadas");
   for(var source:sources)checkSource(source.url(),prefs);
   prefs.edit().remove("failed:"+id).apply();
  }catch(Exception e){prefs.edit().putBoolean("failed:"+id,true).putString("url:"+id,uri.toString()).apply();}
 }
 private static String key(String s){return TariffSourceMonitor.digest(s.getBytes(java.nio.charset.StandardCharsets.UTF_8));}
 private static void checkSource(URI source,android.content.SharedPreferences prefs){
  String key=key(source.toString());
  try{
   if(!TariffSourceMonitor.allowed(source))throw new IOException("Fonte não autorizada");
   var c=(HttpsURLConnection)source.toURL().openConnection();
   c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(15000);
   c.setRequestProperty("User-Agent","PontoRota-TariffWatch/1.0");
   byte[] bytes;
   try{
    if(c.getResponseCode()!=200)throw new IOException("HTTP "+c.getResponseCode());
    try(var in=c.getInputStream();var out=new ByteArrayOutputStream()){
     byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>4_000_000)throw new IOException("Fonte extensa");out.write(b,0,n);}
     bytes=out.toByteArray();
    }
   }finally{c.disconnect();}
   if(bytes.length==0)throw new IOException("Fonte vazia");
   if(source.toString().equals(OfficialDutraFreeFlow.SOURCE)){
    // The act page includes dynamic navigation. Compare the tariff annex itself.
    boolean matches=OfficialDutraFreeFlow.matchesOfficialAct(new String(bytes,java.nio.charset.StandardCharsets.ISO_8859_1));
    var edit=prefs.edit().putString("url:"+key,source.toString())
     .putString("checked:"+key,Instant.now().toString()).remove("failed:"+key);
    if(matches)edit.remove("pending:source:"+key);
    else edit.putBoolean("pending:source:"+key,true);
    edit.apply();return;
   }
   String hash=TariffSourceMonitor.digest(bytes);
   var change=TariffSourceMonitor.compare(prefs.getString("hash:"+key,""),hash);
   var edit=prefs.edit().putString("hash:"+key,hash).putString("url:"+key,source.toString())
    .putString("checked:"+key,Instant.now().toString()).remove("failed:"+key);
   if(change==TariffSourceMonitor.Change.CHANGED)edit.putBoolean("pending:source:"+key,true).putString("url:"+key,source.toString());
   edit.apply();
  }catch(Exception e){prefs.edit().putBoolean("failed:"+key,true).putString("url:"+key,source.toString()).apply();}
 }
 private static void checkPolicy(Context ctx,TariffRevisionLedger.Policy policy,NationalTollCatalog.Catalog catalog,
                                  android.content.SharedPreferences prefs){
  String key="pending:policy:"+key(policy.concessionRoot().toString());
  try{
   var root=SourceDiscovery.fetchRegisteredConcession(policy.concessionRoot());
   var rootLink=new SourceDiscovery.Link("Concessão",root.url(),SourceDiscovery.Kind.CONCESSION,
     URI.create(SourceDiscovery.DIRECTORY),SourceDiscovery.ContractStatus.UNCONFIRMED);
   var links=SourceDiscovery.sources(root,rootLink).stream().filter(l->l.kind()==SourceDiscovery.Kind.REVISIONS).toList();
   if(links.size()!=1)throw new IOException("Revisões não identificadas");
   var page=SourceDiscovery.fetchRevisions(links.get(0));
   int year=LocalDate.now(ZoneId.of("America/Sao_Paulo")).getYear();
   var items=new ArrayList<>(SourceDiscovery.history(page,Set.of(year,year-1)));
   var docs=new LinkedHashMap<URI,SourceDiscovery.HistoryLink>();
   for(var h:items){
    if(h.document())docs.putIfAbsent(h.url(),h);
    else for(var d:SourceDiscovery.history(SourceDiscovery.fetchHistoryYear(h),Set.of()))if(d.document())docs.putIfAbsent(d.url(),d);
   }
   var candidates=docs.values().stream().filter(d->{String n=d.label().toLowerCase(Locale.ROOT);
     return n.startsWith("decis")||n.startsWith("delibera")||n.startsWith("resolu");})
     .sorted(Comparator.comparing((SourceDiscovery.HistoryLink h)->h.url().toString()).reversed()).toList();
   var revisions=new ArrayList<TariffRevisionLedger.Revision>();boolean pending=candidates.size()>12||candidates.isEmpty();
   com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(ctx);
   for(var doc:candidates.stream().limit(12).toList()){
    List<TariffRevisionLedger.Revision> accepted=List.of();
    LocalDate effective=null;
    try{
     byte[] bytes=SourceDiscovery.fetchHistoryDocument(doc);
     try(var pdf=com.tom_roush.pdfbox.pdmodel.PDDocument.load(bytes)){
      if(pdf.getNumberOfPages()<=30){
       var stripper=new com.tom_roush.pdfbox.text.PDFTextStripper();stripper.setSortByPosition(true);
       var act=RegulatoryActReader.parse(doc,Instant.now(),bytes,stripper.getText(pdf));
       effective=act.effective();
       if(act.status()==RegulatoryActReader.Status.CANDIDATE)
        accepted=TariffRevisionLedger.fromAct(policy,doc,act,catalog);
      }
     }
    }catch(Exception ignored){}
    if(accepted.isEmpty())try{
     var legis=AnttLegislation.fetch(policy,doc);
     if(legis.isPresent()){
      effective=legis.get().effective();
      accepted=TariffRevisionLedger.fromLegislation(policy,doc,legis.get(),catalog);
     }
    }catch(Exception ignored){}
    if(accepted.isEmpty()){
     final LocalDate date=effective;
     boolean historical=date!=null&&policy.plazas().values().stream().flatMap(Collection::stream)
      .allMatch(id->catalog.tolls().stream().filter(t->t.id().equals(id.id())).findFirst()
       .map(t->t.validFrom()!=null&&date.isBefore(t.validFrom())).orElse(false));
     if(!historical)pending=true;
    }else revisions.addAll(accepted);
   }
   if(!revisions.isEmpty())new TariffWatchStore(ctx).add(revisions);
   prefs.edit().putBoolean(key,pending).putString("url:"+key,policy.concessionRoot().toString())
    .putString("policyChecked:"+key,Instant.now().toString()).apply();
  }catch(Exception e){prefs.edit().putBoolean(key,true).putString("url:"+key,policy.concessionRoot().toString()).apply();}
 }
}
