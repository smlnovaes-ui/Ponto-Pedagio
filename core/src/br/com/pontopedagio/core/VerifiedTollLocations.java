package br.com.pontopedagio.core;

import java.util.*;

/**
 * Independent geographic evidence for identified official tariff records.
 * Coordinates are approximate centres of mapped toll roofs, not surveyed lanes.
 * OpenStreetMap contributors, ODbL https://www.openstreetmap.org/copyright
 * Tariffs remain sourced to the regulator/operator in each original record.
 */
public final class VerifiedTollLocations {
 private VerifiedTollLocations(){}
 public record Evidence(String id,String road,String uf,int km,String name,String latitude,String longitude,String mapUrl){}
 private static final List<Evidence> SITES=List.of(
  new Evidence("anttp6","BR-116","SP",86900,"Moreira César","-22.93020214","-45.36090666","https://www.openstreetmap.org/way/558596432"),
  new Evidence("artesp-sp070-114","SP-070","SP",114000,"Caçapava","-23.15588868","-45.69801938","https://www.openstreetmap.org/way/293931665"),
  new Evidence("artesp-sp070-92","SP-070","SP",92500,"São José dos Campos","-23.28337986","-45.86069188","https://www.openstreetmap.org/way/293934016"),
  new Evidence("artesp-sp070-57","SP-070","SP",57800,"Guararema","-23.38410812","-46.15387722","https://www.openstreetmap.org/way/293934015")
 );
 public static Optional<Evidence> find(NationalTollCatalog.Toll toll){
  return SITES.stream().filter(s->s.id().equals(toll.id())&&s.road().equals(toll.road())&&s.uf().equals(toll.uf())&&s.km()==toll.kmMeters()&&
   NationalPlazaCatalog.norm(s.name()).equals(NationalPlazaCatalog.norm(toll.name()))).findFirst();
 }
 /** Enrich only exact reconciled identities. Do not modify tariff dates or sources. */
 public static NationalTollCatalog.Catalog apply(NationalTollCatalog.Catalog catalog){
  var rows=new ArrayList<NationalTollCatalog.Toll>();
  for(var t:catalog.tolls()){
   var evidence=find(t);
   if(evidence.isPresent()&&TollSemantics.active(t)){
    var e=evidence.get();
    t=new NationalTollCatalog.Toll(t.id(),t.name(),t.concession(),t.road(),t.uf(),t.municipality(),t.kmMeters(),
     e.latitude(),e.longitude(),t.regulator(),"Crescente e Decrescente",t.type(),t.status(),t.tariffs(),t.validFrom(),t.validTo(),
     t.sourceKind(),t.sourceUrl(),t.retrievedAt());
   }
   rows.add(t);
  }
  return new NationalTollCatalog.Catalog(rows,catalog.retrievedAt(),catalog.rejected(),catalog.coveredUfs());
 }
}
