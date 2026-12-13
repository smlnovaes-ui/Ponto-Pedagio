package br.com.pontopedagio.core;
import java.util.*;
import static br.com.pontopedagio.core.Nexus.*;
public class RoundTripIntegrationTest {
 static void check(boolean value){if(!value)throw new AssertionError();}
 public static void main(String[] args){
  Intake i=new Intake();
  i.answer(Field.APPOINTMENT,"Empresa: Teste\nAss: QA-001\nOrigem: Rua A 10, Lorena SP\nDestino: Rua B 20, Belo Horizonte MG");
  i.answer(Field.REVIEW,"Confirmar dados");i.answer(Field.DOCUMENT,"Não tenho");i.answer(Field.DATE,"13/12/2026");i.answer(Field.VEHICLE,"Carro ABC1D23");i.answer(Field.CATEGORY,"Passeio (2 eixos)");i.answer(Field.RETURN,"Dirigindo");
  var req=i.beginRouteResearch();
  var a=new OpenRouting.Geometry(List.of(new GeoRouteMatcher.Coordinate(-22,-45),new GeoRouteMatcher.Coordinate(-22,-44.99)),1030,80);
  var b=new OpenRouting.Geometry(List.of(new GeoRouteMatcher.Coordinate(-22,-44.99),new GeoRouteMatcher.Coordinate(-22,-45)),1040,90);
  var x=new RouteWorkflow.Outcome(req.revision(),RouteWorkflow.Status.ROUTE_CANDIDATES,List.of(a),"ida");
  var y=new RouteWorkflow.Outcome(req.revision(),RouteWorkflow.Status.ROUTE_CANDIDATES,List.of(b),"volta");
  check(req.returnsDriving());check(req.origin().contains("Rua A"));check(i.acceptRoundTrip(req,new RouteWorkflow.RoundTrip(x,y)));
  i.chooseRouteHypothesis(0);i.chooseReturnHypothesis(0);check(i.chosenRouteHypothesis().orElseThrow().equals(a));check(i.chosenReturnHypothesis().orElseThrow().equals(b));check(i.acceptedAudit().isEmpty());
  i.reopenImport();check(i.chosenReturnHypothesis().isEmpty());check(!i.acceptRoundTrip(req,new RouteWorkflow.RoundTrip(x,y)));
  System.out.println("8 verificações ida/retorno aprovadas");
 }
}
