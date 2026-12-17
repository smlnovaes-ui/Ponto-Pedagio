package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

/** RioSP BR-101: full passenger-car tariff varies by local passage time. */
public final class OfficialRioSantosFreeFlow {
 private OfficialRioSantosFreeFlow(){}
 public static final String TARIFF_SOURCE="https://rodovias.motiva.com.br/riosp/noticias/2026/agosto/pedagios-da-via-dutra-e-da-rio-santos-terao-novos-valores-a-partir/";
 public static final String RULE_SOURCE="https://rodovias.motiva.com.br/riosp/central-de-ajuda/duvidas-frequentes/";
 public static final Instant OBSERVED=Instant.parse("2026-12-17T20:12:00Z");
 private static final LocalDate START=LocalDate.of(2026,9,1);
 private static final ZoneId ZONE=ZoneId.of("America/Sao_Paulo");
 private static final Map<String,Integer> SITES=Map.of("free_flow_itaguai",414900,"free_flow_mangaratiba",447300,"free_flow_paraty",538500);
 private static final BigDecimal WEEKDAY=new BigDecimal("4.90"),HIGH=new BigDecimal("8.10");
 public static boolean matches(NationalTollCatalog.Toll t){
  return t.road().equals("BR-101")&&t.uf().equals("RJ")&&NationalPlazaCatalog.norm(t.concession()).equals("riosp")&&
   Objects.equals(SITES.get(NationalPlazaCatalog.norm(t.name())),t.kmMeters())&&
   TollSemantics.kind(t)==TollSemantics.Kind.FREE_FLOW&&TollSemantics.confirmedActive(t);
 }
 public static boolean hasRule(NationalTollCatalog.Toll t){
  return matches(t)&&t.sourceKind()==NationalTollCatalog.SourceKind.OFFICIAL_OPERATOR&&t.sourceUrl().equals(TARIFF_SOURCE)&&
   HIGH.equals(t.tariffs().get("riosp_fim_feriado"))&&WEEKDAY.equals(t.carTariff());
 }
 /** A date-only request is closed only when the price is constant throughout the day. */
 public static BigDecimal rate(NationalTollCatalog.Toll t,LocalDate day){
  if(!hasRule(t)||t.verifiedTariff(1,day)==null||day.getYear()!=2026)return null;
  BigDecimal first=rate(t,day.atStartOfDay());
  for(LocalTime time:List.of(LocalTime.of(6,0),LocalTime.of(18,0),LocalTime.of(23,59))){
   if(!Objects.equals(first,rate(t,day.atTime(time))))return null;
  }
  return first;
 }
 /** Local time in São Paulo; holiday windows follow the operator's published rule. */
 public static BigDecimal rate(NationalTollCatalog.Toll t,LocalDateTime local){
  if(local==null||!hasRule(t)||local.getYear()!=2026||t.verifiedTariff(1,local.toLocalDate())==null)return null;
  LocalDate d=local.toLocalDate();LocalTime time=local.toLocalTime();
  if(d.getDayOfWeek()==DayOfWeek.SATURDAY||d.getDayOfWeek()==DayOfWeek.SUNDAY||
    (d.getDayOfWeek()==DayOfWeek.FRIDAY&&!time.isBefore(LocalTime.of(18,0)))||
    (d.getDayOfWeek()==DayOfWeek.MONDAY&&time.isBefore(LocalTime.of(6,0))))return HIGH;
  for(LocalDate holiday:HOLIDAYS){
   if(d.equals(holiday.minusDays(1))&&!time.isBefore(LocalTime.of(18,0))||
      d.equals(holiday)||
      d.equals(holiday.plusDays(1))&&time.isBefore(LocalTime.of(6,0)))return HIGH;
  }
  return WEEKDAY;
 }
 private static final List<LocalDate> HOLIDAYS=List.of("2026-01-01","2026-04-03","2026-04-21","2026-05-01",
  "2026-09-07","2026-10-12","2026-11-02","2026-11-15","2026-11-20","2026-12-25","2027-01-01")
  .stream().map(LocalDate::parse).toList();
 public static NationalTollCatalog.Catalog apply(NationalTollCatalog.Catalog catalog,Instant observed){
  LocalDate day=observed.atZone(ZONE).toLocalDate();
  var rows=new ArrayList<NationalTollCatalog.Toll>();
  for(var t:catalog.tolls()){
   if(matches(t)&&!t.retrievedAt().isAfter(observed)&&
      (t.validFrom()==null||!t.validFrom().isAfter(day))){
    t=new NationalTollCatalog.Toll(t.id(),t.name(),t.concession(),t.road(),t.uf(),t.municipality(),t.kmMeters(),
     t.latitude(),t.longitude(),t.regulator(),"Crescente e Decrescente",t.type(),t.status(),
     Map.of("categoria_1",WEEKDAY,"riosp_fim_feriado",HIGH),START,null,
     NationalTollCatalog.SourceKind.OFFICIAL_OPERATOR,TARIFF_SOURCE,observed);
   }
   rows.add(t);
  }
  return new NationalTollCatalog.Catalog(rows,catalog.retrievedAt(),catalog.rejected(),catalog.coveredUfs());
 }
 public static NationalTollCatalog.Catalog reobserve(NationalTollCatalog.Catalog catalog,String tariffHtml,String ruleHtml,Instant observed){
  String a=plain(tariffHtml),b=plain(ruleHtml);
  String section=a.substring(Math.max(0,a.indexOf("rio santos",Math.max(0,a.indexOf("via dutra")))));
  for(String term:List.of("paraty km 538 cobranca bidirecional r 4 90 em dias uteis e r 8 10",
    "mangaratiba km 447 cobranca bidirecional r 4 90 em dias uteis e r 8 10",
    "itaguai km 414 cobranca bidirecional r 4 90 em dias uteis e r 8 10"))
   if(!section.contains(term))throw new IllegalArgumentException("Tabela Rio-Santos alterada");
  int heading=b.indexOf("saiba onde estao localizados os porticos do free flow");
  if(heading<0)throw new IllegalArgumentException("Tabela atual Rio-Santos não localizada");
  b=b.substring(heading,Math.min(b.length(),heading+700));
  if(!a.contains("setembro de 2026")||!b.contains("km 414 itaguai r 4 90")||
     !b.contains("km 447 mangaratiba r 4 90")||!b.contains("km 538 paraty r 4 90")||
     !b.contains("km 414 itaguai r 8 10")||!b.contains("km 447 mangaratiba r 8 10")||!b.contains("km 538 paraty r 8 10"))
   throw new IllegalArgumentException("Tarifa Rio-Santos alterada");
  for(String term:List.of("18h de sexta feira","6h de segunda feira","feriados"))
   if(!b.contains(term))throw new IllegalArgumentException("Regra Rio-Santos alterada");
  return apply(catalog,observed);
 }
 private static String plain(String s){
  if(s==null||s.length()>4_000_000)throw new IllegalArgumentException("Fonte inválida");
  return java.text.Normalizer.normalize(HtmlEntities.decode(s.replaceAll("(?s)<[^>]+>"," ")),java.text.Normalizer.Form.NFD)
   .replaceAll("\\p{M}","").toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+"," ").strip();
 }
}
