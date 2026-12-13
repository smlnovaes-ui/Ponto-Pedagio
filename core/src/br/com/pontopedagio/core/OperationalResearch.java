package br.com.pontopedagio.core;
import java.time.*;import java.util.*;
/** Route alternatives and tariff sources are independent inputs. A hypothesis never certifies an actual trip. */
public final class OperationalResearch{
 private OperationalResearch(){}
 public record RouteOption(SequentialAssociation.Route route,String source,Map<Integer,String> scopes,boolean coverageReviewed){
  public RouteOption{Objects.requireNonNull(route);if(source==null||source.isBlank())throw new IllegalArgumentException("Fonte da rota ausente");scopes=Map.copyOf(scopes);for(int ix:scopes.keySet())if(ix<0||ix>=route.points().size())throw new IllegalArgumentException("Escopo fora da rota");}
 }
 public record Candidate(String routeId,Map<String,StatementAudit.Geography> geography,StatementAudit.Result preview){public Candidate{geography=Map.copyOf(geography);}}
 public record Outcome(long revision,List<Candidate> candidates,String reason){public Outcome{candidates=List.copyOf(candidates);}}
 public static Outcome investigate(Intake intake,List<RouteOption> options,List<Pesquisador.Evidence> evidence){
  long revision=intake.revision();var selected=intake.selectedPassages();
  var routes=options.stream().map(RouteOption::route).toList();
  var result=SequentialAssociation.correlate(selected,routes,Map.of());var out=new ArrayList<Candidate>();
  for(var alt:result.alternatives()){
   if(!alt.extraIds().isEmpty()||!alt.missingPoints().isEmpty()||alt.pairs().size()!=selected.size())continue;
   var option=options.stream().filter(r->r.route().id().equals(alt.routeId())).findFirst().orElseThrow();
   if(!option.coverageReviewed())continue;
   var geo=new HashMap<String,StatementAudit.Geography>();
   for(var pair:alt.pairs()){var p=pair.point();var cross=new Cartografo.Crossing(p.plaza(),p.direction(),0,Duration.ZERO);geo.put(pair.transactionId(),new StatementAudit.Geography(cross,option.source(),false,option.scopes().getOrDefault(pair.pointIndex(),"")));}
   // No preview tariff or geographic approval until the driver confirms the option and its specific scope.
   out.add(new Candidate(option.route().id(),geo,intake.audit(geo,evidence,false)));
  }
  return new Outcome(revision,out,out.isEmpty()?"Sem hipótese de cobertura completa":"Confirme a hipótese de percurso e os trechos tarifários");
 }
 public static boolean confirm(Intake intake,Outcome outcome,Candidate candidate,List<Pesquisador.Evidence> evidence,boolean routeAndScopeConfirmed,boolean coverageReviewed,boolean online){
  return confirmWithResearch(intake,outcome,candidate,evidence,routeAndScopeConfirmed,coverageReviewed,online,null);
 }
 public static boolean confirmWithResearch(Intake intake,Outcome outcome,Candidate candidate,List<Pesquisador.Evidence> evidence,boolean routeAndScopeConfirmed,boolean coverageReviewed,boolean online,CorrectiveResearch.Specialist researcher){
  if(!online||!routeAndScopeConfirmed||!coverageReviewed||outcome.revision()!=intake.revision()||!outcome.candidates().contains(candidate))return false;
  var confirmed=new HashMap<String,StatementAudit.Geography>();
  candidate.geography().forEach((id,g)->confirmed.put(id,new StatementAudit.Geography(g.crossing(),g.proof(),true,g.scope())));
  var result=CorrectiveResearch.run(intake.selectedPassages(),intake.value(Nexus.Field.CATEGORY),new CorrectiveResearch.Inputs(confirmed,evidence,true),null,researcher,()->intake.revision()==outcome.revision(),3);
  if(result.state()!=PontoLoop.State.SUCCESS)return false;
  return intake.acceptAudit(outcome.revision(),result.inputs().geography(),result.inputs().evidence(),true);
 }
}
