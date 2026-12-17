package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

public class OfficialAnchietaImigrantesCatalogTest {
 static int count;
 static void check(boolean b){if(!b)throw new AssertionError("falha "+count);count++;}
 public static void main(String[] args){
  var old=new NationalTollCatalog.Toll("old","Riacho Grande","Ecovias","SP-150","SP","",31106,"","","ARTESP","","Praça física","Ativa",
   Map.of("categoria_1",new BigDecimal("38.70")),LocalDate.of(2025,7,1),null,NationalTollCatalog.SourceKind.AUXILIARY,"https://fonte",Instant.EPOCH);
  var input=new NationalTollCatalog.Catalog(List.of(old),Instant.EPOCH,0,Set.of("SP"));
  var result=OfficialAnchietaImigrantesCatalog.apply(input);
  check(result.tolls().size()==5);check(!TollSemantics.active(result.tolls().get(0)));
  check(result.tolls().get(0).validTo().equals(LocalDate.of(2026,11,30)));
  var flow=result.tolls().stream().filter(NationalCatalogQuality::freeFlow).toList();
  check(flow.size()==4);check(flow.stream().allMatch(t->t.verifiedTariff(1,LocalDate.of(2026,12,17)).equals(new BigDecimal("20.30"))));
  check(flow.stream().filter(t->!t.latitude().isEmpty()).count()==3);
  check(flow.stream().allMatch(t->t.verifiedTariff(1,LocalDate.of(2026,11,30))==null));
  check(flow.stream().anyMatch(t->t.road().equals("SP-160")&&t.kmMeters()==37300&&t.direction().equals("Capital")));
  check(flow.stream().anyMatch(t->t.road().equals("SP-160")&&t.kmMeters()==29360&&t.direction().equals("Litoral")));
  check(flow.stream().filter(t->t.road().equals("SP-150")&&t.kmMeters()==33610).count()==2);
  check(flow.stream().allMatch(t->t.sourceKind()==NationalTollCatalog.SourceKind.OFFICIAL_STATE&&t.sourceUrl().equals(OfficialAnchietaImigrantesCatalog.SOURCE)));
  check(flow.stream().allMatch(t->t.validTo().equals(LocalDate.of(2027,6,30))));
  check(flow.stream().allMatch(t->new BigDecimal("20.30").equals(t.verifiedTariff(1,LocalDate.of(2026,12,1)))));
  check(flow.stream().noneMatch(t->t.road().equals("SP-160")&&t.kmMeters()<30000&&t.direction().equals("Capital")));
  var southPortal=flow.stream().filter(t->t.road().equals("SP-160")&&t.direction().equals("Litoral")).findFirst().orElseThrow();
  var north=new OpenRouting.Geometry(List.of(new GeoRouteMatcher.Coordinate(-23.793,-46.5953399),new GeoRouteMatcher.Coordinate(-23.790,-46.5953399)),330d,20d);
  var south=new OpenRouting.Geometry(List.of(north.points().get(1),north.points().get(0)),330d,20d);
  check(FixedFreeFlowRules.hasFixedRule(southPortal));
  var monitor=new NationalTollCatalog.Toll("ecovias-siga-facil-2026-SP-160-Capital",southPortal.name(),southPortal.concession(),
   southPortal.road(),southPortal.uf(),southPortal.municipality(),southPortal.kmMeters(),southPortal.latitude(),southPortal.longitude(),
   southPortal.regulator(),"Capital",southPortal.type(),southPortal.status(),southPortal.tariffs(),southPortal.validFrom(),southPortal.validTo(),
   southPortal.sourceKind(),southPortal.sourceUrl(),southPortal.retrievedAt());
  check(!FixedFreeFlowRules.hasFixedRule(monitor));
  check(!OfficialAnchietaImigrantesCatalog.matchesDirection(north,southPortal));
  check(OfficialAnchietaImigrantesCatalog.matchesDirection(south,southPortal));
  check(NationalTollCatalog.encode(result).equals(NationalTollCatalog.encode(OfficialAnchietaImigrantesCatalog.apply(result))));
  System.out.println(count+" verificações Siga Fácil aprovadas");
 }
}
