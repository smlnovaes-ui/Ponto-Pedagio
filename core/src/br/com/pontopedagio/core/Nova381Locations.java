package br.com.pontopedagio.core;

import java.util.*;

/** ANTT registry coordinates republished by Teraserv. Keep the source distinction. */
public final class Nova381Locations {
 private Nova381Locations(){}
 public record Site(String id,int km,String lat,String lon,String page,boolean kmConflict){}
 private static final String BASE="https://www.teraserv.com.br/ferramentas/pedagios/mg/free-flow-";
 private static final List<Site> SITES=List.of(
  new Site("nova381-p01",411850,"-19.743897","-43.615283",BASE+"caete-p01",false),
  new Site("nova381-p02",342270,"-19.853947","-43.132689",BASE+"joao-monlevade-p02",true),
  new Site("nova381-p03",280150,"-19.609967","-42.766233",BASE+"jaguaracu-p03",false),
  new Site("nova381-p04",227500,"-19.348242","-42.433175",BASE+"belo-oriente-p04",false),
  new Site("nova381-p05",176550,"-19.028744","-42.147708",BASE+"governador-valadares-p05",false)
 );
 public static Optional<Site> find(NationalTollCatalog.Toll t){
  if(!t.road().equals("BR-381")||!t.uf().equals("MG")||!NationalPlazaCatalog.norm(t.concession()).equals("nova_381"))return Optional.empty();
  return SITES.stream().filter(s->s.id().equals(t.id())&&s.km()==t.kmMeters()).findFirst();
 }
 public static NationalTollCatalog.Catalog apply(NationalTollCatalog.Catalog catalog){
  var rows=new ArrayList<NationalTollCatalog.Toll>();
  for(var t:catalog.tolls()){
   var site=find(t);
   if(site.isPresent()&&TollSemantics.active(t)){
    var s=site.get();
    t=new NationalTollCatalog.Toll(t.id(),t.name(),t.concession(),t.road(),t.uf(),t.municipality(),t.kmMeters(),
     s.lat(),s.lon(),t.regulator(),"Crescente e Decrescente",t.type(),t.status(),t.tariffs(),t.validFrom(),t.validTo(),
     t.sourceKind(),t.sourceUrl(),t.retrievedAt());
   }rows.add(t);
  }
  return new NationalTollCatalog.Catalog(rows,catalog.retrievedAt(),catalog.rejected(),catalog.coveredUfs());
 }
}
