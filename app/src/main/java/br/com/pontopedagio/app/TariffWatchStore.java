package br.com.pontopedagio.app;

import android.content.Context;
import android.util.AtomicFile;
import br.com.pontopedagio.core.TariffRevisionLedger;
import br.com.pontopedagio.core.ArtespPublicationReader;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class TariffWatchStore {
 private static final Object LOCK=new Object();
 private final AtomicFile file;
 TariffWatchStore(Context context){file=new AtomicFile(new File(context.getFilesDir(),"tariff-revisions-v1.txt"));}
 List<TariffRevisionLedger.Revision> load(){
  synchronized(LOCK){
   if(!file.getBaseFile().exists()&&!new File(file.getBaseFile().getPath()+".bak").exists())return List.of();
   try(var in=file.openRead();var out=new ByteArrayOutputStream()){
    byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>2_000_000)throw new IOException("Registro extenso");out.write(b,0,n);}
    return TariffRevisionLedger.decode(out.toString(StandardCharsets.UTF_8.name()));
   }catch(IOException|RuntimeException ex){throw new IllegalStateException("Registro de revisões indisponível",ex);}
  }
 }
 void add(Collection<TariffRevisionLedger.Revision> incoming)throws IOException{
  synchronized(LOCK){
   var merged=TariffRevisionLedger.merge(load(),incoming);
   write(merged);
  }
 }
 /** Keep previously recorded evidence when a state act conflicts with it. */
 boolean addState(br.com.pontopedagio.core.StateTariffReader.Batch batch)throws IOException{
  synchronized(LOCK){
   var merged=load();boolean pending=batch.pending();
   for(var r:batch.revisions()){
    try{merged=TariffRevisionLedger.merge(merged,List.of(r));}
    catch(IllegalArgumentException ex){pending=true;}
   }
   write(merged);return pending;
  }
 }
 /** Preserve unrelated revisions and replace only explicitly referenced official acts. */
 boolean addState(ArtespPublicationReader.Batch batch)throws IOException{
  synchronized(LOCK){
   var merged=new ArrayList<>(load());boolean conflict=batch.pending();
   for(var r:batch.revisions()){
    int at=-1;for(int i=0;i<merged.size();i++){
     var old=merged.get(i);
     if(old.identity().id().equals(r.identity().id())&&old.from().equals(r.from())){at=i;break;}
    }
    if(at<0){merged.add(r);continue;}
    var old=merged.get(at);
    if(!old.identity().equals(r.identity())){conflict=true;continue;}
    if(old.source().equals(r.source())||ArtespPublicationReader.descendsFrom(r.source(),old.source(),batch.supersedes())){
     if(old.price().compareTo(r.price())!=0&&(old.source().equals(r.source())||!ArtespPublicationReader.descendsFrom(r.source(),old.source(),batch.supersedes()))){conflict=true;continue;}
     merged.set(at,r);
    }else if(ArtespPublicationReader.descendsFrom(old.source(),r.source(),batch.supersedes())){
     // An earlier act cannot replace its rectification.
    }else if(old.price().compareTo(r.price())!=0)conflict=true;
   }
   write(TariffRevisionLedger.merge(List.of(),merged));return conflict;
  }
 }
 private void write(Collection<TariffRevisionLedger.Revision> merged)throws IOException{
   byte[] bytes=TariffRevisionLedger.encode(merged).getBytes(StandardCharsets.UTF_8);
   FileOutputStream out=null;
   try{out=file.startWrite();out.write(bytes);file.finishWrite(out);}
   catch(IOException|RuntimeException e){if(out!=null)file.failWrite(out);throw e;}
 }
 static android.content.SharedPreferences prefs(Context context){return context.getSharedPreferences("tariff-watch-v1",Context.MODE_PRIVATE);}
 static boolean dutraRulePending(Context context){
  String key=br.com.pontopedagio.core.TariffSourceMonitor.digest(
   br.com.pontopedagio.core.OfficialDutraFreeFlow.SOURCE.getBytes(StandardCharsets.UTF_8));
  return prefs(context).getBoolean("pending:source:"+key,false);
 }
 static boolean hasPending(Context context){
  return prefs(context).getAll().entrySet().stream().anyMatch(e->e.getKey().startsWith("pending:")&&Boolean.TRUE.equals(e.getValue()));
 }
 static String summary(Context context){
  var p=prefs(context);int pending=0,failed=0;var details=new StringBuilder();
  for(var entry:new TreeMap<>(p.getAll()).entrySet())if(Boolean.TRUE.equals(entry.getValue())){
   String k=entry.getKey(),id="";
   if(k.startsWith("pending:")){pending++;id=k.substring(k.lastIndexOf(':')+1);}
   if(k.startsWith("failed:")){failed++;id=k.substring(7);}
   if(!id.isEmpty()&&details.length()<900)details.append("\n").append(p.getString("url:"+id,"Fonte pendente"));
  }
  StringBuilder states=new StringBuilder();
  for(var state:br.com.pontopedagio.core.StateTariffReader.State.values()){String s=state.name();
   states.append("\n").append(s).append(": ").append(p.getInt("stateDocs:"+s,0)).append(" atos, ")
    .append(p.getInt("stateApplied:"+s,0)).append(" registros aplicados, ").append(p.getInt("stateFailures:"+s,0))
    .append(" falhas. ").append(p.getString("stateLast:"+s,"Ainda não consultado."));
  }
  return "Acompanhamento de tarifas: "+p.getString("lastCycle","ainda não concluído")+
   "\nFontes cadastradas no último ciclo: "+p.getInt("sources",0)+
   " | Concessões federais localizadas: "+p.getInt("roots",0)+
   "\nNomes sem correspondência única: "+(p.getInt("unresolved",-1)<0?"consulta indisponível":p.getInt("unresolved",0))+
   "\nEscopos com aplicação automática: "+p.getInt("automaticScopes",0)+
   "\nARTESP/SP: "+p.getInt("artespDocuments",0)+" atos consultados, "+p.getInt("artespRevisions",0)+
   " registros conciliados no último ciclo. "+p.getString("artespLastCycle","Ainda não consultado.")+
   " | Alterações ou atos pendentes: "+pending+" | Falhas de consulta: "+failed+
   "\nRevisões registradas: "+new TariffWatchStore(context).load().size()+details;
 }
 static String stateCoverage(Context context){
  var catalog=new NationalCatalogRepository(context).load();
  var today=java.time.LocalDate.now(java.time.ZoneId.of("America/Sao_Paulo"));
  var coverage=new StringBuilder();
  for(String uf:List.of("SP","MG","RJ")){
   long physical=0,flow=0,verified=0,unconfirmed=0;
   for(var t:catalog.tolls())if(t.uf().equals(uf)&&br.com.pontopedagio.core.TollSemantics.confirmedActive(t)){
    var kind=br.com.pontopedagio.core.TollSemantics.kind(t);
    if(kind==br.com.pontopedagio.core.TollSemantics.Kind.PHYSICAL)physical++;
    else if(br.com.pontopedagio.core.NationalCatalogQuality.freeFlow(t)){flow++;continue;}
    else continue;
    if(t.verifiedTariff(1,today)!=null||t.at(today).carExempt())verified++;else unconfirmed++;
   }
   coverage.append("\n").append(uf).append(" · ").append(physical).append(" praças físicas, ")
    .append(verified).append(" com tarifa de automóvel verificada hoje, ").append(unconfirmed)
    .append(" sem confirmação, ").append(flow).append(" registros Free Flow.");
  }
  var holds=new StateControlStore(context).load();
  for(var h:holds)if(h.through()==null||!h.through().isBefore(today))
   coverage.append("\nSuspensão ").append(h.uf()).append(" · ").append(h.concession().replace('_',' '))
    .append(" · ato ").append(h.act()).append("/").append(h.year()).append(" · ").append(h.source());
  return "Cobertura do catálogo"+coverage;
 }

}
