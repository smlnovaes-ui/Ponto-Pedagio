package br.com.pontopedagio.core;

import java.util.*;

/** Keep dated official evidence when a refresh only supplies auxiliary prices. */
public final class PreserveVerifiedTolls {
 private PreserveVerifiedTolls(){}
 public static NationalTollCatalog.Catalog apply(NationalTollCatalog.Catalog current,NationalTollCatalog.Catalog previous){
  var old=new HashMap<String,List<NationalTollCatalog.Toll>>();
  for(var t:previous.tolls())old.computeIfAbsent(NationalTollCatalog.identity(t),k->new ArrayList<>()).add(t);
  var rows=new ArrayList<NationalTollCatalog.Toll>();
  for(var t:current.tolls()){
   var matches=old.getOrDefault(NationalTollCatalog.identity(t),List.of());
   if(matches.size()==1&&TollSemantics.active(t)){
    var p=matches.get(0);
    boolean same=TollSemantics.active(p)&&t.concession().equalsIgnoreCase(p.concession())&&
     TollSemantics.kind(t)==TollSemantics.kind(p);
    boolean evidence=p.verifiedTariff(1,p.evidenceDate())!=null;
    boolean newer=t.verifiedTariff(1,t.evidenceDate())!=null&&!t.retrievedAt().isBefore(p.retrievedAt());
    if(same&&evidence&&!newer){
     String lat=t.latitude(),lon=t.longitude();
     if(lat.isBlank()||lon.isBlank()){lat=p.latitude();lon=p.longitude();}
     t=new NationalTollCatalog.Toll(t.id(),t.name(),t.concession(),t.road(),t.uf(),t.municipality(),t.kmMeters(),
      lat,lon,t.regulator(),t.direction(),t.type(),t.status(),p.tariffs(),p.validFrom(),p.validTo(),
      p.sourceKind(),p.sourceUrl(),p.retrievedAt());
    }
   }
   rows.add(t);
  }
  return new NationalTollCatalog.Catalog(rows,current.retrievedAt(),current.rejected(),current.coveredUfs());
 }
}
