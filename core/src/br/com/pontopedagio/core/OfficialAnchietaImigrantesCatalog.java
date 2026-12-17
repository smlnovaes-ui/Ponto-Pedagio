package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

/** Siga Fácil replaces the two physical tolls from 1 December 2026. */
public final class OfficialAnchietaImigrantesCatalog {
 private OfficialAnchietaImigrantesCatalog(){}
 public static final String SOURCE="https://www.ecoviasimigrantes.com.br/noticias/releases-institucionais/pedagio-eletronico-comeca-a-operar-no-sistema-anchieta-imigrantes-a-0h-de-1o-de-dezembro-267057";
 private static final LocalDate START=LocalDate.of(2026,12,1);
 // Date of the source verification. A later date requires renewed tariff evidence.
 private static final Instant VERIFIED=Instant.parse("2026-12-17T16:00:00Z");
 private record Site(String road,int km,String direction){}
 private static final List<Site> SITES=List.of(new Site("SP-150",33000,"Litoral"),new Site("SP-150",33000,"Capital"),
  new Site("SP-160",29000,"Litoral"),new Site("SP-160",37000,"Capital"));

 public static NationalTollCatalog.Catalog apply(NationalTollCatalog.Catalog catalog){
  Objects.requireNonNull(catalog);var rows=new ArrayList<NationalTollCatalog.Toll>();
  var ids=new HashSet<String>();
  for(var t:catalog.tolls()){
   if(t.id().startsWith("ecovias-siga-facil-2026-"))continue;
   String name=NationalPlazaCatalog.norm(t.name());
   boolean replaced=t.uf().equals("SP")&&TollSemantics.kind(t)==TollSemantics.Kind.PHYSICAL&&
    ((t.road().equals("SP-150")&&t.kmMeters()==31106&&name.contains("riacho_grande"))||
     (t.road().equals("SP-160")&&t.kmMeters()==32381&&name.contains("piratininga")));
   if(replaced){
    t=new NationalTollCatalog.Toll(t.id(),t.name(),t.concession(),t.road(),t.uf(),t.municipality(),t.kmMeters(),t.latitude(),t.longitude(),
     t.regulator(),t.direction(),t.type(),"Inativa",t.tariffs(),t.validFrom(),START.minusDays(1),t.sourceKind(),t.sourceUrl(),t.retrievedAt());
   }
   rows.add(t);ids.add(t.id());
  }
  for(var s:SITES){
   String id="ecovias-siga-facil-2026-"+s.road()+"-"+s.direction();
   if(!ids.add(id))continue;
   // The operator publishes kilometre markers, without precise coordinates.
   rows.add(new NationalTollCatalog.Toll(id,"Siga Fácil km "+s.km()/1000+" sentido "+s.direction(),"Ecovias Imigrantes",
    s.road(),"SP","",s.km(),"","","ARTESP",s.direction(),"Free Flow","Ativa",Map.of("categoria_1",new BigDecimal("20.30")),
    START,null,NationalTollCatalog.SourceKind.OFFICIAL_OPERATOR,SOURCE,VERIFIED));
  }
  return new NationalTollCatalog.Catalog(rows,catalog.retrievedAt(),catalog.rejected(),catalog.coveredUfs());
 }
}
