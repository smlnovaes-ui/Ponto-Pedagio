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
  check(flow.stream().allMatch(t->t.latitude().isEmpty()&&t.longitude().isEmpty()));
  check(flow.stream().allMatch(t->t.verifiedTariff(1,LocalDate.of(2026,11,30))==null));
  check(flow.stream().anyMatch(t->t.road().equals("SP-160")&&t.kmMeters()==37300&&t.direction().equals("Capital")));
  check(flow.stream().anyMatch(t->t.road().equals("SP-160")&&t.kmMeters()==29300&&t.direction().equals("Litoral")));
  check(flow.stream().filter(t->t.road().equals("SP-160")).allMatch(t->t.name().contains("+300")));
  check(flow.stream().filter(t->t.road().equals("SP-150")&&t.kmMeters()==33000).count()==2);
  check(flow.stream().allMatch(t->t.sourceUrl().endsWith("/servicos/tarifas-pedagio")));
  check(NationalTollCatalog.encode(result).equals(NationalTollCatalog.encode(OfficialAnchietaImigrantesCatalog.apply(result))));
  System.out.println(count+" verificações Siga Fácil aprovadas");
 }
}
