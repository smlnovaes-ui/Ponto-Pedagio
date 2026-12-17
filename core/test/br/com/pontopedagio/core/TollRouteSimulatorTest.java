package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

public class TollRouteSimulatorTest {
 static int n;
 static void ok(boolean value){if(!value)throw new AssertionError("falha "+n);n++;}
 static NationalTollCatalog.Toll toll(String id,String name,int km,String lat,String lon,String direction,String tariff){
  return new NationalTollCatalog.Toll(id,name,"RioSP","BR-116","SP","SP",km,lat,lon,"ANTT",direction,"Praça física","Ativa",
   Map.of("categoria_1",new BigDecimal(tariff)),null,null,NationalTollCatalog.SourceKind.OFFICIAL_ANTT,"https://fonte",Instant.EPOCH);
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
   toll("moreira","Moreira César Sul",87000,"-22.93","-45.36","Crescente","17.10"),
   toll("jacarei","Jacareí Sul",165100,"-23.3","-46.01","Crescente","8.20"),
   toll("guararema","Guararema Sul",180700,"-23.34","-46.15","Crescente","4.60"),
   toll("aruja","Arujá Sul",204300,"-23.41","-46.36","Crescente","4.60")
  ),Instant.EPOCH,0,Set.of("SP"));
  var simulation=TollRouteSimulator.simulate(geometry,catalog,LocalDate.of(2026,12,17));
  ok(simulation.physical().size()==4);
  ok(simulation.physicalWithoutCarTariff()==0);
  ok(simulation.physicalTotal().compareTo(new BigDecimal("34.50"))==0);
  ok(simulation.freeFlow().isEmpty());
  var ready=TollRouteSimulator.assess(geometry,simulation,catalog,LocalDate.of(2026,12,17));
  ok(ready.readyForFixedTotal());ok(ready.blockers().isEmpty());
  var noCharge=new TollRouteSimulator.Simulation(List.of(),List.of(),BigDecimal.ZERO,0);
  var noChargeAssessment=TollRouteSimulator.assess(geometry,noCharge,catalog,LocalDate.of(2026,12,17));
  ok(!noChargeAssessment.readyForFixedTotal());ok(noChargeAssessment.blockers().get(0).contains("Nenhum ponto"));
  var portal=toll("portal","Pórtico",180700,"-23.34","-46.15","Crescente","1.00");
  portal=new NationalTollCatalog.Toll(portal.id(),portal.name(),portal.concession(),portal.road(),portal.uf(),portal.municipality(),portal.kmMeters(),portal.latitude(),portal.longitude(),portal.regulator(),portal.direction(),"Free Flow",portal.status(),portal.tariffs(),portal.validFrom(),portal.validTo(),portal.sourceKind(),portal.sourceUrl(),portal.retrievedAt());
  var withPortal=new NationalTollCatalog.Catalog(List.of(catalog.tolls().get(0),catalog.tolls().get(1),catalog.tolls().get(2),catalog.tolls().get(3),portal),Instant.EPOCH,0,Set.of("SP"));
  var portalSimulation=new TollRouteSimulator.Simulation(simulation.physical(),List.of(new TollRouteSimulator.Passage(portal,1,1)),simulation.physicalTotal(),0);
  var portalAssessment=TollRouteSimulator.assess(geometry,portalSimulation,withPortal,LocalDate.of(2026,12,17));
  ok(!portalAssessment.readyForFixedTotal());ok(portalAssessment.blockers().stream().anyMatch(s->s.contains("Free Flow")));
  System.out.println(n+" verificações da simulação local do catálogo aprovadas");
 }
}
