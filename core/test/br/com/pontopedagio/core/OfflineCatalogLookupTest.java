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
  var federal=NationalTollCatalog.findLocal(catalog,"moreira cesar","sp");
  check(federal.size()==1,"P6 physical plaza must appear once");
  var p6=federal.get(0);
  var date=p6.evidenceDate();
  check(p6.verifiedTariff(1,date).equals(new BigDecimal("17.10")),"P6 car");
  check(p6.verifiedTariff(2,date).equals(new BigDecimal("34.20")),"P6 category 2");
  check(p6.verifiedTariff(1,LocalDate.parse("2026-08-31"))==null,"Before effective date");
  check(p6.verifiedTariff(1,LocalDate.parse("2027-01-01"))==null,"Beyond known date");
  var state=NationalTollCatalog.findLocal(catalog,"sp070","SP").stream()
    .filter(t->t.name().equals("Guararema")).findFirst().orElseThrow();
  check(state.verifiedTariff(1,date).equals(new BigDecimal("5.70"))&&state.sourceUrl().startsWith("https://"),"State car and evidence");
  check(state.verifiedTariff(2,date)==null,"Never reuse a car tariff for a truck");
  var truckOnly=new NationalTollCatalog.Toll("truck","truck","","BR-116","SP","",1,"","","ANTT","","","",
    java.util.Map.of("categoria_2",new BigDecimal("34.20")),LocalDate.parse("2026-01-01"),null,
    NationalTollCatalog.SourceKind.OFFICIAL_ANTT,"https://antt.gov.br",p6.retrievedAt());
  check(truckOnly.carTariff()==null&&truckOnly.verifiedTariff(1,date)==null,"Never reuse a truck tariff for a car");
  check(catalog.tolls().stream().filter(t->t.verifiedTariff(1,date)!=null).count()>=36,"ao menos 36 registros oficiais com tarifa de automóvel");
  check(NationalTollCatalog.findLocal(catalog,"cambuí","MG").stream().filter(t->t.verifiedTariff(1,date)!=null).count()==1,"Cambuí sem duplicata tarifada");
  var p1=NationalTollCatalog.findLocal(catalog,"Mairiporã","SP").stream().filter(t->t.verifiedTariff(1,date)!=null).toList();
  check(p1.size()==2&&p1.stream().map(NationalTollCatalog.Toll::direction).distinct().count()==2,"P1: duas posições, sentidos distintos");
  var caete=NationalTollCatalog.findLocal(catalog,"Caeté","MG").stream().filter(t->t.id().equals("nova381-p01")).findFirst().orElseThrow();
  check(caete.type().equals("Free Flow")&&caete.verifiedTariff(1,date).equals(new BigDecimal("15.5")),"Caeté Free Flow e tarifa oficial");
  check(caete.verifiedTariff(2,date)==null&&caete.tariffs().get("nova381_caminhao_pequeno").compareTo(new BigDecimal("31.0"))==0,
    "Preservar categoria da operadora sem inferir equivalência");
  var pocos=NationalTollCatalog.findLocal(catalog,"CMG146","MG").stream().filter(t->t.id().equals("eprsm-pp04")).findFirst().orElseThrow();
  check(pocos.verifiedTariff(1,date).equals(new BigDecimal("10.60")),"Alias rodoviário, estado e vigência");
  check(pocos.verifiedTariff(1,LocalDate.parse("2026-11-15"))==null&&pocos.verifiedTariff(2,date)==null,"Não retroagir vigência ou inferir categoria estadual");
  var guararema=NationalTollCatalog.findLocal(catalog,"Guararema","SP").stream()
    .filter(t->t.verifiedTariff(1,date)!=null).toList();
  check(guararema.stream().filter(t->t.road().equals("BR-116")&&new BigDecimal("4.60").equals(t.verifiedTariff(1,date))).count()==2,
    "Guararema da Dutra: duas posições com o preço da tarifa oficial");
  check(guararema.stream().filter(t->t.road().equals("SP-070")&&new BigDecimal("5.70").equals(t.verifiedTariff(1,date))).count()==1,
    "Não misturar Guararema da Dutra com a SP-070");
  var itatiaia=NationalTollCatalog.findLocal(catalog,"Itatiaia","RJ");
  check(itatiaia.stream().filter(t->new BigDecimal("14.70").equals(t.verifiedTariff(1,date))).count()==2,
    "Tarifa nos dois sentidos sem alterar a posição original do cadastro");
  var nextDay=p6.evidenceDate().plusDays(1);
  check(p6.evidenceDate().equals(date), "A data de evidência usa o fuso de São Paulo");
  check(p6.verifiedTariff(1,nextDay)==null&&new BigDecimal("17.10").equals(p6.lastKnownOfficialTariff(1,nextDay)),
    "Na virada local, mostrar referência histórica sem verificar a nova data");
  check(p6.lastKnownOfficialTariff(1,date)==null&&p6.lastKnownOfficialTariff(1,LocalDate.parse("2026-08-31"))==null,
    "Não usar referência após verificação ou antes da vigência");
  check(new BigDecimal("5.70").equals(state.lastKnownOfficialTariff(1,nextDay))&&state.lastKnownOfficialTariff(2,nextDay)==null,
    "Manter distinção por categoria na referência histórica");
  var auxiliary=new NationalTollCatalog.Toll("aux","aux","","BR-116","SP","",1,"","","","","","",
    p6.tariffs(),p6.validFrom(),null,NationalTollCatalog.SourceKind.AUXILIARY,p6.sourceUrl(),p6.retrievedAt());
  var expired=new NationalTollCatalog.Toll("end","end","","BR-116","SP","",1,"","","","","","",
    p6.tariffs(),p6.validFrom(),date,p6.sourceKind(),p6.sourceUrl(),p6.retrievedAt());
  check(auxiliary.lastKnownOfficialTariff(1,nextDay)==null&&expired.lastKnownOfficialTariff(1,nextDay)==null,
    "Não sugerir preço auxiliar nem preço com vigência encerrada");
  System.out.println("PASS base offline: vigência, categoria, data local e referência histórica");
 }
}
