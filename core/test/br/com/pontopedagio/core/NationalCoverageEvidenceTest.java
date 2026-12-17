package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.nio.file.*;
import java.time.*;
import java.util.*;

public class NationalCoverageEvidenceTest {
 static final LocalDate DAY=LocalDate.of(2026,12,17);
 static final Instant NOW=Instant.parse("2026-12-17T19:02:00Z");
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 static NationalTollCatalog.Toll copy(NationalTollCatalog.Toll t,String id,String lat,String lon){
  return new NationalTollCatalog.Toll(id,t.name(),t.concession(),t.road(),t.uf(),t.municipality(),t.kmMeters(),lat,lon,
   t.regulator(),t.direction(),t.type(),t.status(),t.tariffs(),t.validFrom(),t.validTo(),t.sourceKind(),t.sourceUrl(),t.retrievedAt());
 }
 public static void main(String[] args)throws Exception{
  var assets=Path.of("../app/src/main/assets");
  var catalog=NationalTollCatalog.decode(Files.readString(assets.resolve("national-toll-catalog-v1.snapshot")));
  var artesp=OfficialArtespLocations.parse(Files.readString(assets.resolve("artesp-locais-v1.tsv")));
  var json=Files.readString(assets.resolve("nova381-pedagios-2026-12-17.json"));
  check(catalog.rejected()==0&&catalog.tolls().size()==446);
  check(catalog.tolls().stream().filter(OfficialAnchietaImigrantesCatalog::hasRule).count()==4);
  var reviewed=catalog.tolls().stream().filter(t->OfficialReviewedTariffs.find(t).isPresent()).toList();
  check(reviewed.size()==25);
  for(var t:reviewed){
   var site=OfficialReviewedTariffs.find(t).orElseThrow();
   check(t.verifiedTariff(1,DAY).compareTo(new BigDecimal(site.price()))==0);
   check(t.verifiedTariff(2,DAY)==null);
  }
  var verified=reviewed.get(0);
  var aux=new NationalTollCatalog.Toll(verified.id(),verified.name(),verified.concession(),verified.road(),verified.uf(),
   verified.municipality(),verified.kmMeters(),"","",verified.regulator(),verified.direction(),verified.type(),verified.status(),
   Map.of("categoria_1",new BigDecimal("1.00")),DAY,null,NationalTollCatalog.SourceKind.AUXILIARY,"https://aux.example",NOW.plusSeconds(86400));
  var refreshed=PreserveVerifiedTolls.apply(new NationalTollCatalog.Catalog(List.of(aux),NOW,0,Set.of("MG","RJ")),
   new NationalTollCatalog.Catalog(List.of(verified),NOW,0,Set.of("MG","RJ"))).tolls().get(0);
  check(refreshed.retrievedAt().equals(verified.retrievedAt())&&refreshed.carTariff().equals(verified.carTariff()));
  check(refreshed.verifiedTariff(1,DAY.plusDays(1))==null);
  check(NationalTollCatalog.encode(catalog).equals(NationalTollCatalog.encode(OfficialReviewedTariffs.apply(catalog))));
  try{OfficialReviewedTariffs.reobserve(catalog,OfficialReviewedTariffs.CRISTAIS,"Via Cristais sem tabela",NOW);throw new AssertionError();}
  catch(IllegalArgumentException expected){}
  var html=new StringBuilder("<h1>Via Cristais</h1><table><tr>");
  for(int i=0;i<5;i++)html.append("<th></th>");
  for(int i=1;i<=7;i++)html.append("<th>Praça ").append(i).append("</th>");
  html.append("</tr><tr><td>1</td><td>Automóvel</td><td>2</td><td>Simples</td><td>1</td>");
  for(var t:reviewed.stream().filter(x->x.concession().equals("Via Cristais"))
    .sorted(Comparator.comparingInt(x->OfficialReviewedTariffs.find(x).orElseThrow().number())).toList())
   html.append("<td>").append(OfficialReviewedTariffs.find(t).orElseThrow().price().replace('.',',')).append("</td>");
  html.append("</tr></table>");
  var next=NOW.plusSeconds(86400);
  var reobserved=OfficialReviewedTariffs.reobserve(catalog,OfficialReviewedTariffs.CRISTAIS,html.toString(),next);
  check(reobserved.tolls().stream().filter(t->t.concession().equals("Via Cristais"))
   .allMatch(t->t.verifiedTariff(1,DAY.plusDays(1))!=null));
  try{OfficialReviewedTariffs.reobserve(catalog,OfficialReviewedTariffs.CRISTAIS,html.toString().replace("12,10","99,99"),next);
   throw new AssertionError();}catch(IllegalArgumentException expected){}
  var nova=OfficialNova381Catalog.apply(catalog,json,NOW);
  check(nova.tolls().stream().filter(OfficialNova381Catalog::hasRule).count()==5);
  check(NationalTollCatalog.encode(nova).equals(NationalTollCatalog.encode(OfficialNova381Catalog.apply(nova,json,NOW))));
  var p02=nova.tolls().stream().filter(t->t.id().equals("nova381-p02")).findFirst().orElseThrow();
  check(p02.kmMeters()==345270&&p02.verifiedTariff(1,DAY).compareTo(new BigDecimal("12.90"))==0);
  check(p02.verifiedTariff(1,DAY.plusDays(1))==null);
  var alias=copy(p02,"antt-generated-id",p02.latitude(),p02.longitude());
  var one=new NationalTollCatalog.Catalog(List.of(alias),NOW,0,Set.of("MG"));
  check(OfficialNova381Catalog.apply(one,json,NOW).tolls().get(0).id().equals("nova381-p02"));
  try{OfficialNova381Catalog.apply(catalog,json.replace("345,270","342,270"),NOW);throw new AssertionError();}
  catch(IllegalArgumentException expected){}
  var p01=nova.tolls().stream().filter(t->t.id().equals("nova381-p01")).findFirst().orElseThrow();
  var a=RouteEvidenceTest.p(-19.743897,-43.6165);var b=RouteEvidenceTest.p(-19.743897,-43.6140);
  for(var step:List.of(RouteEvidenceTest.step("BR-381",a,b),RouteEvidenceTest.step("BR-381",b,a))){
   var sim=TollRouteSimulator.simulate(RouteEvidenceTest.geometry(List.of(step)),
    new NationalTollCatalog.Catalog(List.of(p01),NOW,0,Set.of("MG")),DAY);
   check(sim.freeFlow().size()==1&&sim.freeFlowWithoutFixedRule()==0&&sim.fixedFreeFlowTotal().compareTo(new BigDecimal("15.50"))==0);
  }
  var physical=catalog.tolls().stream().filter(t->artesp.find(t).isPresent()&&TollSemantics.active(t)).findFirst().orElseThrow();
  var missing=copy(physical,"different-id","","");
  var input=new NationalTollCatalog.Catalog(List.of(missing),NOW,0,Set.of("SP"));
  var result=artesp.apply(input);check(result.updated()==1&&result.conflicts()==0);
  var located=result.catalog().tolls().get(0);
  check(!located.latitude().isBlank()&&located.sourceUrl().equals(missing.sourceUrl())&&located.retrievedAt().equals(missing.retrievedAt()));
  var conflict=artesp.apply(new NationalTollCatalog.Catalog(List.of(copy(physical,"different-id","-20.123456","-50.123456")),NOW,0,Set.of("SP")));
  check(conflict.conflicts()==1&&conflict.updated()==0);
  var unknown=copy(physical,"unknown","","");
  var report=NationalCoverageAudit.inspect(new NationalTollCatalog.Catalog(List.of(unknown),NOW,0,Set.of("SP")),DAY);
  check(report.activeWithGaps()==1&&report.gapUnknownRadius()==1&&report.withGap("LOCALIZACAO_AUSENTE")==1);
  var oneWay=new NationalTollCatalog.Toll("oneway","Praça","Teste","SP-070","SP","",10000,"-23.0","-45.0","ARTESP",
   "Crescente","Praça física","Ativa",Map.of(),null,null,NationalTollCatalog.SourceKind.AUXILIARY,"",NOW);
  var geometry=RouteEvidenceTest.geometry(List.of(RouteEvidenceTest.step("SP-070",
   RouteEvidenceTest.p(-23.0,-45.001),RouteEvidenceTest.p(-23.0,-44.999))));
  check(TollRouteSimulator.pendingDirection(geometry,new NationalTollCatalog.Catalog(List.of(oneWay),NOW,0,Set.of("SP")),DAY).size()==1);
  var unknownStatus=new NationalTollCatalog.Toll(oneWay.id(),oneWay.name(),oneWay.concession(),oneWay.road(),oneWay.uf(),
   oneWay.municipality(),oneWay.kmMeters(),oneWay.latitude(),oneWay.longitude(),oneWay.regulator(),"Ambos",oneWay.type(),
   "Desconhecida",Map.of(),null,null,oneWay.sourceKind(),"",NOW);
  var unknownCatalog=new NationalTollCatalog.Catalog(List.of(unknownStatus),NOW,0,Set.of("SP"));
  check(TollRouteSimulator.pendingStatus(geometry,unknownCatalog,DAY).size()==1);
  check(NationalCoverageAudit.inspect(unknownCatalog,DAY).withGap("STATUS_PENDENTE")==1);
  var raw=Files.readString(Path.of("test/fixtures/antt-pracas-2026-12-17.csv"));
  var antt=NationalPlazaCatalog.parseOfficialSnapshot(raw,NOW);
  check(antt.plazas().size()==287&&antt.rejected()==2);
  check(antt.plazas().stream().anyMatch(p->p.name().contains("\"Free Flow\"")));
  check(antt.plazas().stream().anyMatch(p->p.name().equals("P4 ITUMBIARA")&&p.status()==NationalPlazaCatalog.Status.UNKNOWN));
  System.out.println("Evidências e cobertura nacional aprovadas");
 }
}
