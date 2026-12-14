package br.com.pontopedagio.core;
import java.time.*;import java.util.*;
import static br.com.pontopedagio.core.Nexus.*;
public class RouteContinuityTest {
 static int checks;static void ok(boolean b){if(!b)throw new AssertionError(checks);checks++;}
 static Intake intake(String id){
  var i=new Intake();i.answer(Field.APPOINTMENT,"Empresa: Teste\nAss: "+id+"\nOrigem: Rua A 10, Lorena SP\nDestino: Rua B 20, Belo Horizonte MG");
  i.answer(Field.REVIEW,"Confirmar dados");i.answer(Field.DOCUMENT,"Não tenho");i.answer(Field.DATE,"13/12/2026");i.answer(Field.VEHICLE,"Carro ABC1D23");i.answer(Field.CATEGORY,"Passeio (2 eixos)");i.answer(Field.RETURN,"Dirigindo");return i;
 }
 static OpenRouting.Geometry geometry(boolean back){var a=new GeoRouteMatcher.Coordinate(-23,-46.02);var b=new GeoRouteMatcher.Coordinate(-23,-45.98);return new OpenRouting.Geometry(back?List.of(b,a):List.of(a,b),4100,200);}
 static Extractor.Transaction tx(String id,int hour,String desc){return new Extractor.Transaction(id,null,LocalDateTime.of(2026,12,13,hour,0),"Carro","ABC1D23",desc,100,Extractor.Kind.PASSAGE,1,1,desc);}
 public static void main(String[] args){
  var i=intake("QA-001");var req=i.beginRouteResearch();var a=geometry(false);var b=geometry(true);
  ok(i.acceptRoundTrip(req,new RouteWorkflow.RoundTrip(new RouteWorkflow.Outcome(req.revision(),RouteWorkflow.Status.ROUTE_CANDIDATES,List.of(a),"ida"),new RouteWorkflow.Outcome(req.revision(),RouteWorkflow.Status.ROUTE_CANDIDATES,List.of(b),"volta"))));
  i.chooseRouteHypothesis(0);i.chooseReturnHypothesis(0);var saved=RouteDraft.capture(i);ok(!saved.isEmpty());
  var restored=intake("QA-001");ok(RouteDraft.restore(restored,saved));ok(restored.chosenRouteHypothesis().orElseThrow().equals(a));ok(restored.chosenReturnHypothesis().orElseThrow().equals(b));ok(restored.acceptedAudit().isEmpty());ok(restored.next().status()!=Status.READY);
  ok(!RouteDraft.restore(intake("QA-002"),saved));ok(!RouteDraft.restore(intake("QA-001"),List.of("INVALID!!")));
  restored.reopenImport();ok(restored.chosenRouteHypothesis().isEmpty());
  var now=Instant.now();var p=new NationalPlazaCatalog.Plaza("fixture","Alfa","BR-116","SP",10000,"Cidade","dupla","crescente",NationalPlazaCatalog.Status.ACTIVE,null,2026,"-23","-46.01",now);
  var q=new NationalPlazaCatalog.Plaza("fixture","Beta","BR-116","SP",11000,"Cidade","dupla","crescente",NationalPlazaCatalog.Status.ACTIVE,null,2026,"-23","-45.99",now);
  var catalog=new NationalPlazaCatalog.Catalog(List.of(p,q),0,now);var legs=List.of(new RouteInvestigation.Leg("Ida",RouteCorridor.discover(a,catalog,LocalDate.of(2026,12,13),80)));
  var first=tx("one",10,"Alfa BR-116/SP KM 10");var second=tx("two",11,"Beta BR-116/SP KM 11");
  var r=RouteStatementHints.inspect(List.of(second,first),legs,catalog);ok(r.sequenceCompatible());ok(r.hints().get(0).status()==RouteStatementHints.Status.CORRIDOR_CANDIDATE);
  ok(!RouteStatementHints.inspect(List.of(tx("x",9,"Beta BR-116/SP KM 11"),first),legs,catalog).sequenceCompatible());
  ok(RouteStatementHints.inspect(List.of(tx("generic",12,"PASSAGEM")),legs,catalog).hints().get(0).status()==RouteStatementHints.Status.NOT_IDENTIFIED);
  var round=new ArrayList<>(legs);round.add(new RouteInvestigation.Leg("Retorno",RouteCorridor.discover(b,catalog,LocalDate.of(2026,12,13),80)));
  var matched=RouteStatementHints.inspect(List.of(first,second,tx("three",12,"Beta BR-116/SP KM 11"),tx("four",13,"Alfa BR-116/SP KM 10")),round,catalog);
  ok(matched.sequenceCompatible());ok(matched.hints().stream().allMatch(h->h.status()==RouteStatementHints.Status.CORRIDOR_CANDIDATE));
  var ambiguous=RouteStatementHints.inspect(List.of(first),round,catalog);ok(ambiguous.sequenceCompatible());ok(ambiguous.hints().get(0).status()==RouteStatementHints.Status.AMBIGUOUS);
  System.out.println(checks+" verificações de continuidade e correlação aprovadas");
 }
}
