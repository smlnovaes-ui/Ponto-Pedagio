package br.com.pontopedagio.core;
import java.io.IOException;
import java.util.*;
import static br.com.pontopedagio.core.SpecialistKnowledge.*;
/** Selects cache or live refresh based on checked outcomes, without bypassing validation. */
public final class NexusStrategy {
 private NexusStrategy(){}
 public record Plan(Strategy strategy,boolean refresh,boolean diagnostic,String reason){}
 public static Plan research(SpecialistKnowledge memory,boolean explicitRefresh){
  if(explicitRefresh)return new Plan(Strategy.FALLBACK,true,true,"Atualização solicitada; reteste explícito");
  try{
   var ranks=memory.prioritize(Capability.SOURCE_DISCOVERY);
   if(ranks.isEmpty())return new Plan(Strategy.FALLBACK,true,true,"Estratégias suspensas; somente reteste, sem aprovação");
   var chosen=ranks.get(0);return new Plan(chosen,chosen==Strategy.FALLBACK,false,"Ordem de pesquisa por resultados avaliados");
  }catch(IOException|RuntimeException e){return new Plan(Strategy.PRIMARY,false,true,"Memória indisponível; pesquisa conservadora");}
 }
 public static ResearchRecovery.Cause recovery(StatementInvestigation.Result investigation,StatementJourney.Result journey){
  if(investigation.matches().isEmpty())return ResearchRecovery.Cause.DOCUMENT;
  if(investigation.matches().stream().anyMatch(m->m.status()==StatementGeography.Status.CONFLICT))return ResearchRecovery.Cause.ROUTE;
  // A source outage is not a question the driver can answer; retry before demanding route hints.
  if(investigation.discoveries().stream().anyMatch(d->d.status()==StatementInvestigation.Status.UNAVAILABLE||d.status()==StatementInvestigation.Status.LIMIT))return ResearchRecovery.Cause.UNAVAILABLE;
  if(investigation.matches().stream().anyMatch(m->m.status()!=StatementGeography.Status.CANDIDATE||m.candidates().size()!=1))return ResearchRecovery.Cause.ROUTE;
  if(journey.status()!=StatementJourney.Status.CANDIDATE){
   // Historical status alone is a research issue, not a missing route description.
   boolean historical=journey.passages().stream().anyMatch(p->p.match().candidates().stream().anyMatch(q->q.status()!=NationalPlazaCatalog.Status.ACTIVE||q.deactivation()!=null));
   if(!historical||journey.legs().stream().anyMatch(l->l.elapsedSeconds()==null||l.elapsedSeconds()<=0)||journey.warnings().stream().anyMatch(w->!w.contains("situação histórica")))return ResearchRecovery.Cause.ROUTE;
  }
  return ResearchRecovery.Cause.TARIFF;
 }
 public static ResearchRecovery.Cause recovery(StatementInvestigation.Result investigation,StatementJourney.Result journey,Verdict geographicCheck){
  if(geographicCheck==Verdict.REJECTED)return ResearchRecovery.Cause.UNAVAILABLE; // internal inconsistent result: retry rather than question driver
  return recovery(investigation,journey);
 }
 public static boolean record(SpecialistKnowledge memory,UUID id,Capability c,Strategy s,Verdict v)throws IOException{
  return memory.learn(new Observation(id,c,s,c.owner,c.reviewer,v));
 }
}
