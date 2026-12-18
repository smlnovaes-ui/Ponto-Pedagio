package br.com.pontopedagio.app;

import android.content.Context;
import br.com.pontopedagio.core.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.*;

/** Records only revisions already accepted by the official-publication validator. */
final class ValidatedInvestigationRecorder {
 private ValidatedInvestigationRecorder(){}
 static void record(Context ctx,NationalTollCatalog.Catalog catalog,List<TariffRevisionLedger.Revision> revisions){
  try{
   var memory=new InvestigationMemory(new File(ctx.getFilesDir(),"investigation-memory-v1").toPath(),Clock.systemUTC());
   var byId=new HashMap<String,NationalTollCatalog.Toll>();for(var t:catalog.tolls())byId.putIfAbsent(t.id(),t);
   var episodes=new ArrayList<InvestigationMemory.Episode>();
   for(var r:revisions){
    var t=byId.get(r.identity().id());if(t==null||!TariffRevisionLedger.Identity.of(t).equals(r.identity())||
      !CoveragePriority.primary(t.uf())||!TollResearchTraining.allowed(r.source()))continue;
    var task=new TollResearchTraining.Task(t,List.of("BASE_TARIFF"),r.from());
    var result=new TollResearchTraining.Result(TollResearchTraining.Outcome.LEADS_FOUND,List.of(),
     List.of(new TollResearchTraining.Attempt(TollResearchTraining.Strategy.REGULATOR,r.source(),"indício")));
    UUID id=UUID.nameUUIDFromBytes(("validated|"+t.id()+"|"+r.from()+"|"+r.sha256()).getBytes(StandardCharsets.UTF_8));
    episodes.add(memory.capture(id,task,result,InvestigationMemory.Verdict.ACCEPTED,Set.of(r.source())));
   }
   memory.rememberAll(episodes);
  }catch(IOException|RuntimeException e){android.util.Log.w("PontoRota","Memória de revisões indisponível",e);}
 }
}
