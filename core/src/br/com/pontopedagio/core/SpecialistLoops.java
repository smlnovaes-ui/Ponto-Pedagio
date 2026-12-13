package br.com.pontopedagio.core;
import java.util.*;import java.io.IOException;
/** Specialist-specific loop policies; a discovered source/route remains a candidate. */
public final class SpecialistLoops{
 private SpecialistLoops(){}
 /** NEXUS: on transport failure retry using a different provider (e.g. cache then refresh).
  * Never replace an ambiguous or conflicting answer by a more convenient one. */
 public static PontoLoop.Result<StatementInvestigation.Result> nexus(List<Extractor.Transaction> records,PontoLoop.Action<StatementInvestigation.Result> first,PontoLoop.Action<StatementInvestigation.Result> fallback,java.util.function.BooleanSupplier current){
  return nexus(records,first,fallback,current,null);
 }
 public static PontoLoop.Result<StatementInvestigation.Result> nexus(List<Extractor.Transaction> records,PontoLoop.Action<StatementInvestigation.Result> first,PontoLoop.Action<StatementInvestigation.Result> fallback,java.util.function.BooleanSupplier current,PontoLoop.Observer observer){
  var strategies=new ArrayList<PontoLoop.Strategy<StatementInvestigation.Result>>();strategies.add(new PontoLoop.Strategy<>("principal",first));if(fallback!=null)strategies.add(new PontoLoop.Strategy<>("alternativa",fallback));
  return PontoLoop.run(strategies,2,r->{
   var v=OperationalEvaluator.discovery(records,r);
   if(v==SpecialistKnowledge.Verdict.REJECTED)return PontoLoop.Check.REJECT;
   if(r.matches().stream().anyMatch(m->m.status()==StatementGeography.Status.CONFLICT||m.status()==StatementGeography.Status.AMBIGUOUS))return PontoLoop.Check.BLOCK;
   if(v==SpecialistKnowledge.Verdict.VERIFIED)return PontoLoop.Check.ACCEPT;
   // Only a failed acquisition permits retry; ambiguity is a real result, not an error to hide.
   return r.discoveries().stream().anyMatch(d->d.status()==StatementInvestigation.Status.UNAVAILABLE)&&r.discoveries().stream().noneMatch(d->d.status()==StatementInvestigation.Status.AMBIGUOUS)?PontoLoop.Check.RETRY:PontoLoop.Check.BLOCK;
  },current,observer);
 }
 /** CARTÓGRAFO: primary and alternate routing services only on transport failure.
  * No-route/invalid responses are blocked; no invented coverage or automatic route selection. */
 public static PontoLoop.Result<RoutingClient.Result> cartografo(java.net.URI primary,java.net.URI secondary,GeoRouteMatcher.Coordinate origin,GeoRouteMatcher.Coordinate destination,RoutingClient.Transport transport){
  var strategies=new ArrayList<PontoLoop.Strategy<RoutingClient.Result>>();
  strategies.add(new PontoLoop.Strategy<>("roteador principal",()->RoutingClient.alternatives(primary,origin,destination,transport)));
  if(secondary!=null&&!secondary.equals(primary))strategies.add(new PontoLoop.Strategy<>("roteador alternativo",()->RoutingClient.alternatives(secondary,origin,destination,transport)));
  return PontoLoop.run(strategies,2,r->switch(r.status()){
   case CANDIDATES -> PontoLoop.Check.ACCEPT;
   case UNAVAILABLE -> PontoLoop.Check.RETRY;
   case INVALID -> PontoLoop.Check.REJECT;
   case NO_ROUTE -> PontoLoop.Check.BLOCK;
  },()->true);
 }
 /** PESQUISADOR: repeat only an unavailable transport, not an empty or contradictory parsed source. */
 public static SourceDiscovery.Page tariff(SourceDiscovery.Link link,TariffInvestigation.Provider provider)throws IOException{
  var result=PontoLoop.run(List.of(new PontoLoop.Strategy<>("consulta",()->provider.tariff(link)),new PontoLoop.Strategy<>("nova conexão",()->provider.tariff(link))),2,
   page->page==null?PontoLoop.Check.REJECT:PontoLoop.Check.ACCEPT,()->true);
  if(result.state()!=PontoLoop.State.SUCCESS)throw new IOException("Fonte indisponível após tentativas limitadas");
  return result.value();
 }
 /** ARGOS: verify input identities independently of totals, no correction of evidence by the auditor. */
 public static boolean argos(List<StatementReview.Candidate> selected,StatementAudit.Result audit){
  if(OperationalEvaluator.total(audit)!=SpecialistKnowledge.Verdict.VERIFIED)return false;
  var expected=new HashMap<String,Extractor.Transaction>();for(var c:selected)if(expected.put(c.transaction().id(),c.transaction())!=null)return false;
  for(var l:audit.lines())if(!Objects.equals(expected.remove(l.transaction().id()),l.transaction()))return false;
  return expected.isEmpty();
 }
}
