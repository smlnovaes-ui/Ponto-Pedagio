package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

public class NationalCatalogReconcilerTest {
 static int n;static void ok(boolean value){if(!value)throw new AssertionError("falha "+n);n++;}
 static NationalTollCatalog.Toll toll(String id,String name,String concession,String road,String uf,String city,int km,String type,String status,
  Map<String,BigDecimal> tariffs,NationalTollCatalog.SourceKind kind,String source){
  return new NationalTollCatalog.Toll(id,name,concession,road,uf,city,km,"-23.0","-46.0","ANTT","",type,status,tariffs,
   LocalDate.of(2026,9,20),null,kind,source,Instant.EPOCH);
 }
 public static void main(String[] args){
  var auxiliary=toll("aux","P02 Sengés","EPR Litoral Pioneiro","BR-151","PR","Sengés",187700,"Praça física","Ativa",
   Map.of("categoria_1",new BigDecimal("8.20")),NationalTollCatalog.SourceKind.OFFICIAL_ANTT,"https://www.gov.br/antt/tarifa");
  var official=toll("official","P02 Sengés","EPR Litoral Pioneiro","PR-151","PR","Sengés",187700,"Praça física","ACTIVE",
   Map.of(),NationalTollCatalog.SourceKind.OFFICIAL_ANTT,"https://dados.antt.gov.br/inventario");
  var free=toll("free","PE01 - Floresta FreeFlow","Via Campo","PR-317","PR","Floresta",137000,"Praça física","ACTIVE",
   Map.of(),NationalTollCatalog.SourceKind.OFFICIAL_ANTT,"https://dados.antt.gov.br/inventario");
  var validator=toll("validator","Validador 7011 Rolândia","EPR Paraná","PR-369","PR","Rolândia",179000,"Praça física","ACTIVE",
   Map.of(),NationalTollCatalog.SourceKind.OFFICIAL_ANTT,"https://dados.antt.gov.br/inventario");
  var historical=toll("old","P1","CONCER (contrato encerrado)","BR-040","RJ","Duque de Caxias",102000,"Praça física","ACTIVE",
   Map.of(),NationalTollCatalog.SourceKind.OFFICIAL_ANTT,"https://dados.antt.gov.br/inventario");
  var current=toll("new","P1 Xerém","Elovias","BR-040","RJ","Duque de Caxias",102000,"Praça física","ACTIVE",
   Map.of("categoria_1",new BigDecimal("21.00")),NationalTollCatalog.SourceKind.OFFICIAL_ANTT,"https://www.gov.br/antt/elovias");
  var legacyRioSp=toll("legacy-rio","Viuvinha Norte","RioSP","BR-116","RJ","Seropédica",208600,"Praça física","Ativa",
   Map.of(),NationalTollCatalog.SourceKind.AUXILIARY,"https://www.gov.br/antt/ccr-rio-sp");
  var currentRio=toll("p05","P05 Viúva Graça (B)","Ecovias Rio Minas","BR-116","RJ","Seropédica",213103,"Praça física","Ativa",
   Map.of("categoria_1",new BigDecimal("17.20")),NationalTollCatalog.SourceKind.OFFICIAL_ANTT,"https://www.gov.br/antt/ecoriominas");
  var trairao=toll("p3","P3 - Trairão","Via Brasil BR-163","BR-163","PA","Trairão",636015,"Praça física","Ativa",
   Map.of("categoria_6",new BigDecimal("313.60")),NationalTollCatalog.SourceKind.OFFICIAL_OPERATOR,"https://viabrasilbr163.com.br/tarifas");
  var catalog=new NationalTollCatalog.Catalog(List.of(auxiliary,official,free,validator,historical,current,legacyRioSp,currentRio,trairao),Instant.EPOCH,0,Set.of("PR","RJ","PA"));
  var result=NationalCatalogReconciler.reconcile(catalog,Instant.parse("2026-12-17T00:00:00Z"));
  ok(result.catalog().tolls().size()==8);ok(result.aliasesMerged()==1);ok(result.freeFlowReclassified()==1);
  ok(result.nonChargeReclassified()==1);ok(result.inactivated()==2);ok(result.carExemptions()==1);
  var senges=result.catalog().tolls().stream().filter(t->t.name().contains("Sengés")).findFirst().orElseThrow();
  ok(senges.road().equals("PR-151"));ok(senges.carTariff().compareTo(new BigDecimal("8.20"))==0);
  var reversed=NationalCatalogReconciler.reconcile(new NationalTollCatalog.Catalog(List.of(official,auxiliary),Instant.EPOCH,0,Set.of("PR")),Instant.EPOCH).catalog().tolls().get(0);
  ok(reversed.road().equals(senges.road()));ok(reversed.carTariff().compareTo(senges.carTariff())==0);
  ok(result.catalog().tolls().stream().filter(t->t.name().contains("Floresta")).allMatch(NationalCatalogQuality::freeFlow));
  ok(result.catalog().tolls().stream().filter(t->t.name().contains("Validador")).allMatch(NationalCatalogQuality::nonCharge));
  ok(!TollSemantics.active(result.catalog().tolls().stream().filter(t->t.id().equals("old")).findFirst().orElseThrow()));
  ok(TollSemantics.active(result.catalog().tolls().stream().filter(t->t.id().equals("new")).findFirst().orElseThrow()));
  ok(!TollSemantics.active(result.catalog().tolls().stream().filter(t->t.id().equals("legacy-rio")).findFirst().orElseThrow()));
  ok(TollSemantics.active(result.catalog().tolls().stream().filter(t->t.id().equals("p05")).findFirst().orElseThrow()));
  var exempt=result.catalog().tolls().stream().filter(t->t.id().equals("p3")).findFirst().orElseThrow();
  ok(exempt.carExempt());ok(exempt.carTariff()==null);ok(!exempt.hasTariff()||exempt.tariffs().containsKey("categoria_6"));
  var quality=NationalCatalogQuality.inspect(result.catalog(),LocalDate.of(2026,12,17));
  ok(quality.blockers()==0);ok(quality.nonCharge()==1);ok(quality.carExemptions()==1);

  var conflict=toll("conflict","P02 Sengés","EPR Litoral Pioneiro","BR-151","PR","Sengés",187700,"Praça física","Ativa",
   Map.of("categoria_1",new BigDecimal("9.99")),NationalTollCatalog.SourceKind.AUXILIARY,"https://auxiliar");
  boolean rejected=false;
  try{NationalCatalogReconciler.reconcile(new NationalTollCatalog.Catalog(List.of(official,auxiliary,conflict),Instant.EPOCH,0,Set.of("PR")),Instant.EPOCH);}
  catch(IllegalArgumentException expected){rejected=expected.getMessage().contains("conflitantes");}
  ok(rejected);
  var valinhos81=toll("v81","Valinhos","AutoBAn (Concessionária do Sistema Anhanguera-Bandeirantes S.A.)","SP-330","SP","Valinhos",81000,"Praça física","Ativa",
   Map.of("categoria_1",new BigDecimal("13.60")),NationalTollCatalog.SourceKind.AUXILIARY,"https://www.artesp.sp.gov.br/pedagios");
  var valinhos82=toll("v82","Valinhos","AutoBAn (Concessionária do Sistema Anhanguera-Bandeirantes S.A.)","SP-330","SP","Valinhos",82000,"Praça física","Ativa",
   Map.of("categoria_1",new BigDecimal("13.60")),NationalTollCatalog.SourceKind.AUXILIARY,"https://www.artesp.sp.gov.br/pedagios");
  var valinhos=NationalCatalogReconciler.reconcile(new NationalTollCatalog.Catalog(List.of(valinhos82,valinhos81),Instant.EPOCH,0,Set.of("SP")),Instant.EPOCH);
  ok(valinhos.aliasesMerged()==1);ok(valinhos.catalog().tolls().size()==1);ok(valinhos.catalog().tolls().get(0).kmMeters()==81000);
  System.out.println(n+" verificações da conciliação semântica aprovadas");
 }
}
