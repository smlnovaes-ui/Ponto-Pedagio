package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.nio.file.*;
import java.time.LocalDate;

public final class OfflineCatalogLookupTest {
 private static void check(boolean result,String message){if(!result)throw new AssertionError(message);}
 public static void main(String[] ignored) throws Exception {
  var path=Path.of("../app/src/main/assets/national-toll-catalog-v1.snapshot");
  var catalog=NationalTollCatalog.decode(Files.readString(path));
  check(catalog.rejected()==0&&catalog.tolls().size()>200,"asset invalid or empty");
  var date=LocalDate.parse("2026-12-16");
  var federal=NationalTollCatalog.findLocal(catalog,"moreira cesar","sp");
  check(federal.size()==1,"P6 physical plaza must appear once");
  var p6=federal.get(0);
  check(p6.verifiedTariff(1,date).equals(new BigDecimal("17.10")),"P6 car");
  check(p6.verifiedTariff(2,date).equals(new BigDecimal("34.20")),"P6 category 2");
  check(p6.verifiedTariff(1,LocalDate.parse("2026-08-31"))==null,"Before effective date");
  check(p6.verifiedTariff(1,LocalDate.parse("2027-01-01"))==null,"Beyond known date");
  var state=NationalTollCatalog.findLocal(catalog,"sp070","SP").stream()
    .filter(t->t.name().equals("Guararema")).findFirst().orElseThrow();
  check(state.verifiedTariff(1,date).equals(new BigDecimal("5.70"))&&state.sourceUrl().startsWith("https://"),"State car and evidence");
  check(state.verifiedTariff(2,date)==null,"Never reuse a car tariff for a truck");
  var truckOnly=new NationalTollCatalog.Toll("truck","truck","","BR-116","SP","",1,"ANTT","","","",
    java.util.Map.of("categoria_2",new BigDecimal("34.20")),LocalDate.parse("2026-01-01"),null,
    NationalTollCatalog.SourceKind.OFFICIAL_ANTT,"https://antt.gov.br",p6.retrievedAt());
  check(truckOnly.carTariff()==null&&truckOnly.verifiedTariff(1,date)==null,"Never reuse a truck tariff for a car");
  System.out.println("8 verificações da base embutida e da consulta offline aprovadas");
 }
}
