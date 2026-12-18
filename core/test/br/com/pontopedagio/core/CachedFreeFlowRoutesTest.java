package br.com.pontopedagio.core;

import java.nio.file.*;
import java.time.*;
import java.util.*;

/** Replay the stored routing responses in both directions with the bundled catalog. */
public class CachedFreeFlowRoutesTest {
 static void check(boolean b,String message){if(!b)throw new AssertionError(message);}
 public static void main(String[] args)throws Exception{
  Path assets=Path.of("../app/src/main/assets");
  var catalog=NationalTollCatalog.decode(Files.readString(assets.resolve("national-toll-catalog-v1.snapshot")));
  var artesp=OfficialArtespLocations.parse(Files.readString(assets.resolve("artesp-locais-v1.tsv")));
  catalog=BundledCatalog.apply(catalog,artesp,Files.readString(assets.resolve("nova381-pedagios-2026-12-17.json")));
  var day=LocalDate.of(2026,12,18);
  for(String destination:List.of("Santos/SP","Belo Horizonte/MG","São Paulo/SP","Poços de Caldas/MG","Juiz de Fora/MG","Vitória/ES")){
   var trip=LocalRouteCache.roundTrip("Lorena/SP",destination,p->Files.readString(assets.resolve(p))).orElseThrow();
   for(var leg:List.of(trip.outbound(),trip.inbound())){
    check(!leg.alternatives().isEmpty(),"Sem geometria "+destination);
    var geometry=leg.alternatives().get(0);
    var sim=TollRouteSimulator.simulate(geometry,catalog,day);
    if(destination.equals("São Paulo/SP")){
     check(sim.freeFlow().size()==5,"Dutra metropolitana deve ter cinco portais no sentido da rota");
     String expected=leg==trip.outbound()?"Crescente":"Decrescente";
     check(sim.freeFlow().stream().allMatch(x->x.toll().direction().equals(expected)),"Sentido oposto na Dutra");
    }
    var keys=new HashSet<String>();
    for(var p:sim.freeFlow()){
     var t=p.toll();String key=t.road()+"|"+t.uf()+"|"+t.latitude()+"|"+t.longitude();
     check(keys.add(key),"Pórtico duplicado "+destination);
    }
    var assessment=TollRouteSimulator.assess(geometry,sim,catalog,day);
    check(assessment.readyForFixedTotal()==assessment.blockers().isEmpty(),"Fechamento inconsistente");
    System.out.println(destination+" | "+(leg==trip.outbound()?"ida":"volta")+" | físicas="+sim.physical().size()+
     " | Free Flow="+sim.freeFlow().size()+" | subtotal="+sim.confirmedTotal()+" | pendências="+assessment.blockers().size());
   }
  }
 }
}
