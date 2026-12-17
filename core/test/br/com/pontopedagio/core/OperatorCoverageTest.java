package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.nio.file.*;
import java.time.*;
import java.util.*;

public class OperatorCoverageTest {
 static void check(boolean condition){if(!condition)throw new AssertionError();}
 static void price(BigDecimal value,String expected){check(value!=null&&value.compareTo(new BigDecimal(expected))==0);}
 static void rejects(Runnable action){try{action.run();throw new AssertionError("Fonte alterada aceita");}catch(IllegalArgumentException expected){}}
 public static void main(String[] args)throws Exception{
  var catalog=NationalTollCatalog.decode(Files.readString(Path.of("../app/src/main/assets/national-toll-catalog-v1.snapshot")));
  var now=Instant.parse("2026-12-17T21:00:00Z");var day=LocalDate.of(2026,12,17);
  var flow=catalog.tolls().stream().filter(OfficialRioSantosFreeFlow::hasRule).toList();check(flow.size()==3);
  for(var t:flow){
   price(OfficialRioSantosFreeFlow.rate(t,day),"4.90");
   price(OfficialRioSantosFreeFlow.rate(t,LocalDateTime.parse("2026-12-11T17:59:00")),"4.90");
   price(OfficialRioSantosFreeFlow.rate(t,LocalDateTime.parse("2026-12-11T18:00:00")),"8.10");
   price(OfficialRioSantosFreeFlow.rate(t,LocalDateTime.parse("2026-12-14T05:59:00")),"8.10");
   price(OfficialRioSantosFreeFlow.rate(t,LocalDateTime.parse("2026-12-14T06:00:00")),"4.90");
   price(OfficialRioSantosFreeFlow.rate(t,LocalDateTime.parse("2026-11-20T01:00:00")),"8.10");
   check(OfficialRioSantosFreeFlow.rate(t,LocalDate.of(2026,12,11))==null);
   check(OfficialRioSantosFreeFlow.rate(t,LocalDate.of(2026,12,18))==null);
   check(OfficialRioSantosFreeFlow.rate(t,day.plusDays(1))==null);
   check(OfficialRioSantosFreeFlow.rate(t,LocalDateTime.parse("2027-01-01T12:00:00"))==null);
  }
  var ponte=catalog.tolls().stream().filter(t->t.sourceUrl().equals(OfficialReviewedTariffs.ECOPONTE)).findFirst().orElseThrow();
  check(ponte.direction().equals("Decrescente")&&ponte.kmMeters()==322230);
  price(ponte.verifiedTariff(1,day),"6.90");
  var flumi=catalog.tolls().stream().filter(t->t.sourceUrl().equals(OfficialReviewedTariffs.FLUMINENSE)).toList();
  check(flumi.size()==5&&flumi.stream().anyMatch(t->t.name().equals("São Gonçalo")&&t.direction().equals("Crescente")));
  for(var t:flumi)price(t.verifiedTariff(1,day),"10.80");
  var physical=catalog.tolls().stream().filter(OfficialRotaBandeirasCatalog::hasEvidence).toList();check(physical.size()==8);
  check(physical.stream().filter(t->t.latitude().isBlank()).count()==5);
  check(physical.stream().anyMatch(t->t.name().equals("Paulínia B")&&t.direction().equals("Norte")));
  var pap=catalog.tolls().stream().filter(t->t.sourceUrl().equals(OfficialRotaBandeirasCatalog.PAP_URL)).toList();
  check(pap.size()==7&&pap.stream().allMatch(t->TollSemantics.kind(t)==TollSemantics.Kind.NON_CHARGE&&t.carTariff()==null));
  StringBuilder antt=new StringBuilder("Autopista Fluminense<table><tr>");
  for(int i=0;i<5;i++)antt.append("<th></th>");
  for(int i=1;i<=5;i++)antt.append("<th>P").append(i).append("</th>");
  antt.append("</tr><tr><td>1</td><td>Automóvel</td><td>2</td><td>Simples</td><td>1</td>");
  for(int i=0;i<5;i++)antt.append("<td>10,80</td>");
  antt.append("</tr></table>");
  check(OfficialReviewedTariffs.reobserve(catalog,OfficialReviewedTariffs.FLUMINENSE,antt.toString(),now)
   .tolls().stream().filter(t->t.sourceUrl().equals(OfficialReviewedTariffs.FLUMINENSE)).allMatch(t->t.retrievedAt().equals(now)));
  rejects(()->OfficialReviewedTariffs.reobserve(catalog,OfficialReviewedTariffs.FLUMINENSE,antt.toString().replace("10,80","11,80"),now));
  var table=Files.readString(Path.of("test/fixtures/rota-bandeiras-tabela-2026.html"));
  var papTable=Files.readString(Path.of("test/fixtures/rota-bandeiras-pap-2026.txt"));
  var refreshed=OfficialRotaBandeirasCatalog.reobserve(catalog,table,now);
  check(refreshed.tolls().stream().filter(t->t.sourceUrl().equals(OfficialRotaBandeirasCatalog.PAP_URL))
   .allMatch(t->t.retrievedAt().equals(OfficialRotaBandeirasCatalog.OBSERVED)));
  refreshed=OfficialRotaBandeirasCatalog.reobservePap(refreshed,papTable,now);
  check(refreshed.tolls().stream().filter(t->t.sourceUrl().equals(OfficialRotaBandeirasCatalog.PAP_URL)).allMatch(t->t.retrievedAt().equals(now)));
  rejects(()->OfficialRotaBandeirasCatalog.reobserve(catalog,table.replace("14,00","99,00"),now));
  rejects(()->OfficialRotaBandeirasCatalog.reobservePap(catalog,papTable.replace("4,00","99,00"),now));
  String rio="Rio-Santos: Paraty (km 538) - cobrança bidirecional - R$ 4,90 em dias úteis e R$ 8,10 em finais de semana e feriados; "+
   "Mangaratiba (km 447) - cobrança bidirecional - R$ 4,90 em dias úteis e R$ 8,10 em finais de semana e feriados; "+
   "Itaguaí (km 414) - cobrança bidirecional - R$ 4,90 em dias úteis e R$ 8,10 em finais de semana e feriados. Setembro de 2026";
  String rules="Saiba onde estão localizados os pórticos do free flow. Km 414 Itaguaí R$ 4,90 Km 447 Mangaratiba R$ 4,90 Km 538 Paraty R$ 4,90 "+
   "Km 414 Itaguaí R$ 8,10 Km 447 Mangaratiba R$ 8,10 Km 538 Paraty R$ 8,10. Das 18h de sexta-feira às 6h de segunda-feira. Feriados.";
  check(OfficialRioSantosFreeFlow.reobserve(catalog,rio,rules,now).tolls().stream()
   .filter(OfficialRioSantosFreeFlow::hasRule).allMatch(t->t.retrievedAt().equals(now)));
  rejects(()->OfficialRioSantosFreeFlow.reobserve(catalog,rio.replace("R$ 8,10","R$ 9,10"),rules,now));
  check(NationalTollCatalog.encode(catalog).equals(NationalTollCatalog.encode(
   OfficialRotaBandeirasCatalog.apply(OfficialRioSantosFreeFlow.apply(catalog,OfficialRioSantosFreeFlow.OBSERVED)))));
  System.out.println("Tarifas integrais, Free Flow e Ponto a Ponto verificados");
 }
}
