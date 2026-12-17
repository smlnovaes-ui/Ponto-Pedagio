package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

public class TollRouteSimulatorTest {
 static int n;
 static void ok(boolean value){if(!value)throw new AssertionError("falha "+n);n++;}
 static NationalTollCatalog.Toll toll(String id,String name,int km,String lat,String lon,String direction,String tariff){
  return new NationalTollCatalog.Toll(id,name,"RioSP","BR-116","SP","SP",km,lat,lon,"ANTT",direction,"Praça física","Ativa",
   Map.of("categoria_1",new BigDecimal(tariff)),LocalDate.of(2026,1,1),null,NationalTollCatalog.SourceKind.OFFICIAL_ANTT,"https://fonte",Instant.parse("2026-12-17T16:00:00Z"));
 }
 static List<GeoRouteMatcher.Coordinate> route(){
  var anchors=List.of(
   new GeoRouteMatcher.Coordinate(-22.930,-45.360),
   new GeoRouteMatcher.Coordinate(-23.304,-46.010),
   new GeoRouteMatcher.Coordinate(-23.340,-46.150),
   new GeoRouteMatcher.Coordinate(-23.418,-46.360));
  var out=new ArrayList<GeoRouteMatcher.Coordinate>();
  for(int i=1;i<anchors.size();i++){
   var a=anchors.get(i-1);var b=anchors.get(i);
   for(int step=0;step<16;step++){
    double f=step/16d;out.add(new GeoRouteMatcher.Coordinate(a.lat()+(b.lat()-a.lat())*f,a.lon()+(b.lon()-a.lon())*f));
   }
  }
  out.add(anchors.get(anchors.size()-1));return out;
 }
 public static void main(String[] args){
  var points=route();
  var step=new RouteRoadHints.Step(Set.of("BR-116"),"BR-116",points,100);
  var geometry=new OpenRouting.Geometry(points,130000,7200,List.of(step));
  var catalog=new NationalTollCatalog.Catalog(List.of(
   toll("moreira","Moreira César Sul",87000,"-22.9300","-45.3600","Crescente","17.10"),
   toll("jacarei","Jacareí Sul",165100,"-23.3040","-46.0100","Crescente","8.20"),
   toll("guararema","Guararema Sul",180700,"-23.3400","-46.1500","Crescente","4.60"),
   toll("aruja","Arujá Sul",204300,"-23.4180","-46.3600","Crescente","4.60")
  ),Instant.EPOCH,0,Set.of("SP"));
  var simulation=TollRouteSimulator.simulate(geometry,catalog,LocalDate.of(2026,12,17));
  ok(simulation.physical().size()==4);
  ok(simulation.physicalWithoutCarTariff()==0);
  ok(simulation.physicalTotal().compareTo(new BigDecimal("34.50"))==0);
  ok(simulation.freeFlow().isEmpty());
  var ready=TollRouteSimulator.assess(geometry,simulation,catalog,LocalDate.of(2026,12,17));
  ok(ready.readyForFixedTotal());ok(ready.blockers().isEmpty());
  var wide=new TollRouteSimulator.Passage(simulation.physical().get(1).toll(),1,4924.4);
  var wideCandidate=new TollRouteSimulator.Simulation(List.of(simulation.physical().get(0),wide),List.of(),simulation.physicalTotal(),0);
  var wideAssessment=TollRouteSimulator.assess(geometry,wideCandidate,catalog,LocalDate.of(2026,12,17));
  ok(!wideAssessment.readyForFixedTotal());
  ok(wideAssessment.blockers().stream().anyMatch(b->b.contains("Jacareí")));
  var far=toll("far","Jacareí distante",165100,"-23.304","-46.050","Crescente","8.20");
  var noLocation=toll("unlocated","Praça sem posição",170000,"","","Crescente","5.00");
  var uncertain=new NationalTollCatalog.Catalog(List.of(noLocation),Instant.EPOCH,0,Set.of("SP"));
  ok(TollRouteSimulator.unlocatedOnRoads(geometry,uncertain).size()==1);
  ok(!TollRouteSimulator.assess(geometry,simulation,uncertain,LocalDate.of(2026,12,17)).readyForFixedTotal());
  ok(!TollRouteSimulator.hasLocalRoadEvidence(geometry,new TollRouteSimulator.Passage(far,1,4924)));
  var bidirectional=toll("bidir","Sistema",87000,"-22.93","-45.36","Bidirecional","38.70");
  var directionUnknown=new NationalTollCatalog.Catalog(List.of(bidirectional),Instant.EPOCH,0,Set.of("SP"));
  ok(TollRouteSimulator.pendingDirection(geometry,directionUnknown,LocalDate.of(2026,12,17)).size()==1);
  ok(TollRouteSimulator.simulate(geometry,directionUnknown,LocalDate.of(2026,12,17)).physicalTotal().signum()==0);
  var wrongSegment=new OpenRouting.Geometry(points,130000,7200,List.of(
   new RouteRoadHints.Step(Set.of("SP-150"),"SP-150",points,100),
   new RouteRoadHints.Step(Set.of("BR-116"),"BR-116",points.subList(0,2),1)));
  var wrongSegmentAssessment=TollRouteSimulator.assess(wrongSegment,simulation,catalog,LocalDate.of(2026,12,17));
  ok(!wrongSegmentAssessment.readyForFixedTotal());
  ok(wrongSegmentAssessment.blockers().stream().anyMatch(b->b.contains("Jacareí")));
  var noCharge=new TollRouteSimulator.Simulation(List.of(),List.of(),BigDecimal.ZERO,0);
  var noChargeAssessment=TollRouteSimulator.assess(geometry,noCharge,catalog,LocalDate.of(2026,12,17));
  ok(!noChargeAssessment.readyForFixedTotal());ok(noChargeAssessment.blockers().get(0).contains("Nenhum ponto"));
  var portal=toll("portal","Pórtico",180700,"-23.3400","-46.1500","Crescente","1.00");
  portal=new NationalTollCatalog.Toll(portal.id(),portal.name(),portal.concession(),portal.road(),portal.uf(),portal.municipality(),portal.kmMeters(),portal.latitude(),portal.longitude(),portal.regulator(),portal.direction(),"Free Flow",portal.status(),portal.tariffs(),portal.validFrom(),portal.validTo(),portal.sourceKind(),portal.sourceUrl(),portal.retrievedAt());
  var withPortal=new NationalTollCatalog.Catalog(List.of(catalog.tolls().get(0),catalog.tolls().get(1),catalog.tolls().get(2),catalog.tolls().get(3),portal),Instant.EPOCH,0,Set.of("SP"));
  var portalSimulation=new TollRouteSimulator.Simulation(simulation.physical(),List.of(new TollRouteSimulator.Passage(portal,1,1)),simulation.physicalTotal(),0);
  var portalAssessment=TollRouteSimulator.assess(geometry,portalSimulation,withPortal,LocalDate.of(2026,12,17));
  ok(!portalAssessment.readyForFixedTotal());ok(portalAssessment.blockers().stream().anyMatch(s->s.contains("Free Flow")));
  var actualPortal=TollRouteSimulator.simulateAndAssess(geometry,withPortal,LocalDate.of(2026,12,17));
  ok(actualPortal.simulation().physical().size()==4);
  ok(actualPortal.simulation().freeFlow().size()==1);
  ok(actualPortal.simulation().physicalTotal().compareTo(new BigDecimal("34.50"))==0);
  ok(!actualPortal.readyForFixedTotal());
  var secondRelation=new NationalTollCatalog.Toll("portal2","Pórtico outra relação","RioSP","BR-116","SP","SP",180700,
   "-23.34","-46.15","ANTT","Crescente","Free Flow","Ativa",Map.of(),null,null,NationalTollCatalog.SourceKind.OFFICIAL_ANTT,"https://fonte",Instant.EPOCH);
  var relations=new NationalTollCatalog.Catalog(List.of(portal,secondRelation),Instant.EPOCH,0,Set.of("SP"));
  ok(TollRouteSimulator.simulate(geometry,relations,LocalDate.of(2026,12,17)).freeFlow().size()==1);
  var roundedPortal=new NationalTollCatalog.Toll("rounded","Pórtico arredondado","RioSP","BR-116","SP","SP",165100,
   "-23.3","-46.0","ANTT","Crescente","Free Flow","Ativa",Map.of(),null,null,NationalTollCatalog.SourceKind.OFFICIAL_ANTT,"https://fonte",Instant.EPOCH);
  var roundedCatalog=new NationalTollCatalog.Catalog(List.of(roundedPortal),Instant.EPOCH,0,Set.of("SP"));
  var roundedAssessment=TollRouteSimulator.simulateAndAssess(geometry,roundedCatalog,LocalDate.of(2026,12,17));
  ok(roundedAssessment.simulation().freeFlow().isEmpty());
  ok(TollRouteSimulator.uncertainFreeFlow(geometry,roundedCatalog,LocalDate.of(2026,12,17)).size()==1);
  ok(roundedAssessment.blockers().stream().anyMatch(b->b.contains("Free Flow")));
  String report=RouteTollPlanner.describe(geometry,withPortal,LocalDate.of(2026,12,17));
  ok(report.contains("Pórtico")&&report.contains("Total final pendente"));
  var future=TollRouteSimulator.simulateAndAssess(geometry,catalog,LocalDate.of(2026,12,18));
  ok(future.simulation().physicalWithoutCarTariff()==4);ok(!future.readyForFixedTotal());
  ok(RouteTollPlanner.describe(geometry,catalog,LocalDate.of(2026,12,18)).contains("Tarifa não confirmada"));
  var exempt=new NationalTollCatalog.Toll("exempt","Praça com passagem livre","RioSP","BR-116","SP","SP",87000,"-22.93","-45.36","ANTT","Crescente","Praça física","Ativa",
   Map.of(TollSemantics.CAR_EXEMPTION_MARKER,BigDecimal.ZERO),null,null,NationalTollCatalog.SourceKind.OFFICIAL_OPERATOR,"https://fonte/isencao",Instant.EPOCH);
  var validator=new NationalTollCatalog.Toll("validator","Validador 7011","RioSP","BR-116","SP","SP",165100,"-23.3","-46.01","ANTT","Crescente","Praça física","Ativa",
   Map.of(),null,null,NationalTollCatalog.SourceKind.OFFICIAL_ANTT,"https://fonte/validador",Instant.EPOCH);
  var resolved=TollRouteSimulator.simulate(geometry,new NationalTollCatalog.Catalog(List.of(exempt,validator),Instant.EPOCH,0,Set.of("SP")),LocalDate.of(2026,12,17));
  ok(resolved.physical().size()==1);ok(resolved.freeFlow().isEmpty());ok(resolved.physicalWithoutCarTariff()==0);ok(resolved.physicalTotal().compareTo(BigDecimal.ZERO)==0);
  System.out.println(n+" verificações da simulação local do catálogo aprovadas");
 }
}
