package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

public class RouteEvidenceTest {
 static final LocalDate DAY=LocalDate.of(2026,12,17);
 static int n;
 static void check(boolean b){if(!b)throw new AssertionError("falha "+n);n++;}
 static GeoRouteMatcher.Coordinate p(double lat,double lon){return new GeoRouteMatcher.Coordinate(lat,lon);}
 static RouteRoadHints.Step step(String road,GeoRouteMatcher.Coordinate... points){
  return new RouteRoadHints.Step(road.isEmpty()?Set.of():Set.of(road),road,List.of(points),60);
 }
 static OpenRouting.Geometry geometry(List<RouteRoadHints.Step> steps){
  var points=new ArrayList<GeoRouteMatcher.Coordinate>();for(var s:steps)points.addAll(s.geometry());
  return new OpenRouting.Geometry(points,100000,3600,steps);
 }
 public static void main(String[] args){
  var base=new NationalTollCatalog.Toll("artesp-sp070-114","Caçapava","Ecovias Leste Paulista","SP-070","SP","",114000,"","","ARTESP","Bidirecional","Praça física","Ativo",
   Map.of("categoria_1",new BigDecimal("5.80")),LocalDate.of(2026,7,1),null,NationalTollCatalog.SourceKind.OFFICIAL_OPERATOR,"https://fonte",Instant.parse("2026-12-17T16:00:00Z"));
  var wrong=new NationalTollCatalog.Toll(base.id(),base.name(),base.concession(),"SP-150",base.uf(),base.municipality(),base.kmMeters(),"","",base.regulator(),base.direction(),base.type(),base.status(),base.tariffs(),base.validFrom(),null,base.sourceKind(),base.sourceUrl(),base.retrievedAt());
  var catalog=VerifiedTollLocations.apply(new NationalTollCatalog.Catalog(List.of(base,wrong),Instant.EPOCH,0,Set.of("SP")));
  var located=catalog.tolls().get(0);check(!located.latitude().isEmpty());check(catalog.tolls().get(1).latitude().isEmpty());
  check(located.sourceUrl().equals(base.sourceUrl())&&located.retrievedAt().equals(base.retrievedAt()));
  check(NationalTollCatalog.encode(catalog).equals(NationalTollCatalog.encode(VerifiedTollLocations.apply(catalog))));
  var a=p(-23.1559,-45.70);var b=p(-23.1559,-45.696);
  for(var road:List.of(geometry(List.of(step("SP-070",a,b))),geometry(List.of(step("SP-070",b,a))))){
   var sim=TollRouteSimulator.simulate(road,catalog,DAY);check(sim.physical().size()==1);check(sim.physicalTotal().compareTo(new BigDecimal("5.80"))==0);
  }
  var flowCatalog=OfficialAnchietaImigrantesCatalog.apply(new NationalTollCatalog.Catalog(List.of(),Instant.EPOCH,0,Set.of()));
  var x=p(-23.8018847,-46.5115);var y=p(-23.8018847,-46.5092);
  for(var road:List.of(geometry(List.of(step("SP-150",x,y))),geometry(List.of(step("SP-150",y,x))))){
   var sim=TollRouteSimulator.simulate(road,flowCatalog,DAY);check(sim.freeFlow().size()==1);
   check(sim.fixedFreeFlowTotal().compareTo(new BigDecimal("20.30"))==0);check(sim.freeFlowWithoutFixedRule()==0);
   check(TollRouteSimulator.simulate(road,flowCatalog,DAY.plusDays(1)).fixedFreeFlowTotal().compareTo(new BigDecimal("20.30"))==0);
   check(TollRouteSimulator.simulate(road,flowCatalog,LocalDate.of(2027,7,1)).fixedFreeFlowTotal().signum()==0);
  }
  var east=p(-23.45826,-46.345558);var south=p(-23.763668,-46.540975);
  var forward=geometry(List.of(step("SP-070",east),step("",east),step("SP-021",east,south),step("",south),step("SP-150",south)));
  var reverse=geometry(List.of(step("SP-150",south),step("",south),step("SP-021",south,east),step("",east),step("SP-070",east)));
  for(var road:List.of(forward,reverse)){
   var estimates=RodoanelSpmarSections.estimate(road,DAY);check(estimates.size()==2);
   check(estimates.stream().map(RodoanelSpmarSections.Estimate::tariff).reduce(BigDecimal.ZERO,BigDecimal::add).compareTo(new BigDecimal("10.00"))==0);
   check(RodoanelSpmarSections.estimate(road,DAY.plusDays(1)).size()==2);
  }
  check(RodoanelSpmarSections.estimate(geometry(List.of(step("SP-021",east,south))),DAY).isEmpty());
  check(!TollRouteSimulator.simulateAndAssess(forward,flowCatalog,DAY).readyForFixedTotal());
  System.out.println(n+" verificações de evidência geográfica aprovadas");
 }
}
