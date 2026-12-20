package br.com.pontopedagio.core;

import java.nio.file.*;
import java.time.*;
import java.math.BigDecimal;
import java.util.*;

/** Replays two OSRM/OSM route snapshots and checks the production bundled catalog. */
public final class PenedoRioTollTest {
 static final LocalDate DAY=LocalDate.of(2026,12,20);
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 static OpenRouting.Geometry line(String road,GeoRouteMatcher.Coordinate... points){
  var p=List.of(points);return new OpenRouting.Geometry(p,2000,120,List.of(new RouteRoadHints.Step(Set.of(road),road,p,120)));
 }
 static NationalTollCatalog.Catalog catalog(List<NationalTollCatalog.Toll> rows){
  return new NationalTollCatalog.Catalog(rows,Instant.EPOCH,0,Set.of("RJ","SP"));
 }
 public static void main(String[] args)throws Exception{
  var assets=Path.of("../app/src/main/assets");
  var all=BundledCatalog.apply(NationalTollCatalog.decode(Files.readString(assets.resolve("national-toll-catalog-v1.snapshot"))),
   OfficialArtespLocations.parse(Files.readString(assets.resolve("artesp-locais-v1.tsv"))),
   Files.readString(assets.resolve("nova381-pedagios-2026-12-17.json")));
  var a=new GeoRouteMatcher.Coordinate(-22.4409531,-44.5240711);
  var b=new GeoRouteMatcher.Coordinate(-22.9110137,-43.2093727);
  for(String leg:List.of("ida","volta")){
   var parsed=RoutingClient.parse(Files.readString(Path.of("test/fixtures/penedo-rio-osrm-"+leg+".json")),
    leg.equals("ida")?a:b,leg.equals("ida")?b:a);
   check(parsed.status()==RoutingClient.Status.CANDIDATES,"rota "+leg);
   var result=TollRouteSimulator.simulateAndAssess(parsed.routes().get(0),all,DAY);
   var sim=result.simulation();
   check(result.readyForFixedTotal(),leg+" "+result.blockers());
   check(sim.physical().size()==1&&OfficialBlockingPlazas.main(sim.physical().get(0).toll()),"P04 única "+leg);
   check(sim.physicalTotal().compareTo(new BigDecimal("17.20"))==0,"tarifa "+leg);
   check(sim.blockingReview().excluded().size()==1,"P05 fora do subtotal "+leg);
   check(sim.freeFlow().isEmpty(),"Free Flow "+leg);
  }
  var itat=all.tolls().stream().filter(OfficialRioSpLocations::hasLocation).toList();
  check(itat.size()==2,"aliases Itatiaia localizados");
  var site=new GeoRouteMatcher.Coordinate(-22.49488889,-44.56963056);
  var west=new GeoRouteMatcher.Coordinate(-22.49488889,-44.58);
  var east=new GeoRouteMatcher.Coordinate(-22.49488889,-44.56);
  for(var g:List.of(line("BR-116",west,site,east),line("BR-116",east,site,west))){
   var sim=TollRouteSimulator.simulate(g,catalog(itat),DAY);
   check(sim.physical().size()==1&&sim.physicalTotal().compareTo(new BigDecimal("14.70"))==0,"Itatiaia uma vez por sentido");
  }
  var original=itat.get(1);
  var changed=new NationalTollCatalog.Toll(original.id(),original.name(),original.concession(),original.road(),original.uf(),
   original.municipality(),original.kmMeters(),original.latitude(),original.longitude(),original.regulator(),original.direction(),
   original.type(),original.status(),Map.of("categoria_1",new BigDecimal("15.00")),original.validFrom(),original.validTo(),
   original.sourceKind(),original.sourceUrl(),original.retrievedAt());
  var conflict=TollRouteSimulator.simulateAndAssess(line("BR-116",west,site,east),catalog(List.of(itat.get(0),changed)),DAY);
  check(!conflict.readyForFixedTotal()&&conflict.simulation().physicalTotal().signum()==0,"tarifas divergentes não somadas");
  var off=line("BR-116",new GeoRouteMatcher.Coordinate(-22.44,-44.52),new GeoRouteMatcher.Coordinate(-22.43,-44.51));
  check(TollRouteSimulator.simulate(off,catalog(itat),DAY).physical().isEmpty(),"acesso a leste não passa em Itatiaia");
  var main=all.tolls().stream().filter(OfficialBlockingPlazas::main).findFirst().orElseThrow();
  var block=all.tolls().stream().filter(OfficialBlockingPlazas::blocking).findFirst().orElseThrow();
  var p4=new GeoRouteMatcher.Coordinate(-22.716277,-43.716858);
  var p5=new GeoRouteMatcher.Coordinate(-22.715213,-43.730252);
  var access=line("BR-465",new GeoRouteMatcher.Coordinate(-22.7152,-43.731),p5,new GeoRouteMatcher.Coordinate(-22.7152,-43.7295));
  var accessSim=TollRouteSimulator.simulate(access,catalog(List.of(block)),DAY);
  check(accessSim.physical().size()==1&&accessSim.physicalTotal().compareTo(new BigDecimal("17.20"))==0,"cabine de acesso efetivamente percorrida");
  var both=line("BR-116",p5,p4);
  var sim=TollRouteSimulator.simulate(both,catalog(List.of(main,block)),DAY);
  check(sim.physical().size()==1&&sim.blockingReview().excluded().contains(block.id()),"pista principal sem duplicação");
  var unclear=TollRouteSimulator.simulateAndAssess(line("BR-116",p5,new GeoRouteMatcher.Coordinate(-22.7152,-43.7295)),catalog(List.of(block)),DAY);
  check(!unclear.readyForFixedTotal()&&unclear.simulation().physicalTotal().signum()==0,"cabine sem acesso confirmado bloqueia");
  var unknown=new NationalTollCatalog.Toll("unknown","Sem localização","Outra","BR-116","RJ","",1000,"","","ANTT","Ambos",
   "Praça física","Ativa",Map.of(),null,null,NationalTollCatalog.SourceKind.AUXILIARY,"",Instant.EPOCH);
  check(TollRouteSimulator.unlocatedOnRoads(off,catalog(List.of(unknown))).size()==1,"registro sem evidência permanece pendente");
  System.out.println("Penedo ↔ Rio, Itatiaia e cabine de bloqueio: aprovados");
 }
}
