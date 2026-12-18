package br.com.pontopedagio.app;

import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import br.com.pontopedagio.core.*;
import com.valhalla.valhalla.Valhalla;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import static org.junit.Assert.*;

/** QA da segunda fase: rota aprovada -> praças candidatas por perna. */
@RunWith(AndroidJUnit4.class)
public class RoutePlazaTest {
 private static final LocalDate DATE=LocalDate.of(2026,12,17);

 private static AddressResolver.Result point(String name,String uf,double lat,double lon){
  return new AddressResolver.Result(AddressResolver.Status.UNIQUE,
   List.of(new AddressResolver.Entry("Ponto de QA "+name,name,uf,
    new GeoRouteMatcher.Coordinate(lat,lon),"Coordenada pública de teste")));
 }

 private static String key(NationalPlazaCatalog.Plaza p){
  return p.road()+"|"+p.kmMeters()+"|"+p.municipality()+"|"+p.name();
 }

 private static int writeLeg(StringBuilder out,String label,List<RouteCorridor.Candidate> candidates){
  var groups=new LinkedHashMap<String,List<RouteCorridor.Candidate>>();
  for(var c:candidates)groups.computeIfAbsent(key(c.plaza()),ignored->new ArrayList<>()).add(c);
  out.append(label).append(" COUNT ").append(groups.size()).append('\n');
  int n=0;
  for(var group:groups.values()){
   var c=group.get(0);var p=c.plaza();
   var senses=group.stream().map(x->x.plaza().direction()).distinct().toList();
   out.append(label).append(" PRACA ").append(++n).append(" | ")
    .append(p.name()).append(" | ").append(p.road()).append(" | km=")
    .append(String.format(Locale.ROOT,"%.3f",p.kmMeters()/1000.0))
    .append(" | ").append(p.municipality()).append("/").append(p.uf())
    .append(" | ").append(p.concession()).append(" | sentidos=")
    .append(String.join(", ",senses)).append(" | offset=")
    .append(String.format(Locale.ROOT,"%.1f",c.offset())).append("m\n");
  }
  return groups.size();
 }

 private record TariffLeg(int plazas,int withTariff){}
 private static TariffLeg writeTariffLeg(StringBuilder out,String label,List<RouteCorridor.Candidate> candidates,List<NationalTollCatalog.Toll> tolls){
  var groups=new LinkedHashMap<String,List<RouteCorridor.Candidate>>();
  for(var c:candidates)groups.computeIfAbsent(key(c.plaza()),ignored->new ArrayList<>()).add(c);
  out.append(label).append(" COUNT ").append(groups.size()).append('\n');
  int n=0,withTariff=0;
  for(var group:groups.values()){
   var c=group.get(0);var p=c.plaza();
   var toll=tolls.stream().filter(t->t.road().equals(p.road())&&t.uf().equals(p.uf())&&t.kmMeters()==p.kmMeters()&&t.name().equals(p.name())).findFirst().orElse(null);
   String tariff=toll==null||toll.carTariff()==null?"sem tarifa":"R$ "+toll.carTariff().toPlainString();
   if(toll!=null&&toll.carTariff()!=null)withTariff++;
   out.append(label).append(" PRACA ").append(++n).append(" | ").append(p.name()).append(" | ").append(p.road())
    .append(" | km=").append(String.format(Locale.ROOT,"%.3f",p.kmMeters()/1000.0))
    .append(" | ").append(p.municipality()).append("/").append(p.uf())
    .append(" | tarifa auto=").append(tariff).append(" | offset=")
    .append(String.format(Locale.ROOT,"%.1f",c.offset())).append("m\n");
  }
  return new TariffLeg(groups.size(),withTariff);
 }

 private static boolean hasPlaza(TollRouteSimulator.Simulation simulation,String name){
  return simulation.physical().stream().anyMatch(p->p.toll().name().toLowerCase(Locale.ROOT).contains(name));
 }

 private static void writeStoredSimulation(StringBuilder out,String label,TollRouteSimulator.Simulation simulation){
  out.append("PONTO_ROTA_DB_ROTA ").append(label).append('\n');
  out.append("PONTO_ROTA_DB_FISICAS ").append(label).append(" ").append(simulation.physical().size()).append('\n');
  int n=0;
  for(var passage:simulation.physical()){
   var toll=passage.toll();String tariff=toll.carTariff()==null?"sem tarifa":"R$ "+toll.carTariff().setScale(2).toPlainString();
   out.append("PONTO_ROTA_DB PEDAGIO ").append(label).append(" ").append(++n).append(" | ").append(toll.name()).append(" | ")
    .append(toll.road()).append(" | km=").append(String.format(Locale.ROOT,"%.3f",toll.kmMeters()/1000.0))
    .append(" | tarifa auto=").append(tariff).append(" | offset=")
    .append(String.format(Locale.ROOT,"%.1f",passage.offset())).append("m\n");
  }
  out.append("PONTO_ROTA_DB_FREE_FLOW_CANDIDATOS ").append(label).append(" ").append(simulation.freeFlow().size()).append('\n');
  out.append("PONTO_ROTA_DB_TOTAL_CONVENCIONAL ").append(label).append(" R$ ").append(simulation.physicalTotal().setScale(2).toPlainString()).append('\n');
  out.append("PONTO_ROTA_DB_TARIFAS_AUSENTES ").append(label).append(" ").append(simulation.physicalWithoutCarTariff()).append('\n');
 }

 private static TollRouteSimulator.Simulation simulateStoredRoute(StringBuilder out,long revision,String label,AddressResolver.Result origin,AddressResolver.Result destination,Valhalla engine,NationalTollCatalog.Catalog storedCatalog){
  var trip=LocalRoutingBridge.trip(revision,origin,destination,engine::routeRaw,false);
  assertEquals("rota local indisponível: "+label,RouteWorkflow.Status.ROUTE_CANDIDATES,trip.outbound().status());
  var geometry=trip.outbound().alternatives().get(0);
  assertFalse("rota local sem rodovias: "+label,geometry.roads().isEmpty());
  out.append("PONTO_ROTA_DB_GEOMETRIA ").append(label).append(" | distancia_km=")
   .append(String.format(Locale.ROOT,"%.1f",geometry.distanceMeters()/1000.0)).append(" | duracao_min=")
   .append(String.format(Locale.ROOT,"%.0f",geometry.durationSeconds()/60.0)).append(" | rodovias=")
   .append(String.join(", ",geometry.roads())).append('\n');
  var simulation=TollRouteSimulator.simulate(geometry,storedCatalog,DATE);
  var assessment=TollRouteSimulator.assess(geometry,simulation,storedCatalog,DATE);
  writeStoredSimulation(out,label,simulation);
  out.append("PONTO_ROTA_DB_COBERTURA ").append(label).append(" | pracas_fisicas=")
   .append(simulation.physical().size()).append(" | tarifas_ausentes=")
   .append(simulation.physicalWithoutCarTariff()).append('\n');
  out.append("PONTO_ROTA_DB_STATUS ").append(label).append(" | total_fixo=")
   .append(assessment.readyForFixedTotal()?"LIBERADO":"BLOQUEADO").append(" | bloqueios=")
   .append(assessment.blockers().size()).append('\n');
  for(String blocker:assessment.blockers())out.append("PONTO_ROTA_DB_BLOQUEIO ").append(label).append(" | ").append(blocker).append('\n');
  if(label.equals("LORENA_SANTOS")){
   assertFalse("a rota incompleta do catálogo de QA não pode liberar valor fixo",assessment.readyForFixedTotal());
  }
  return simulation;
 }

 @Test public void discoversPlazasByRouteLeg() throws Exception {
  var ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
  var origin=point("Guaratinguetá","SP",-22.8092638,-45.1927257);
  var destination=point("Osasco","SP",-23.5501009,-46.8173580);
  var snapshot=new File(ctx.getFilesDir(),"antt-catalog.json");
  assertTrue("snapshot oficial ANTT ausente",snapshot.isFile());
  var rawCatalog=new String(Files.readAllBytes(snapshot.toPath()),StandardCharsets.UTF_8);
  var sourceFile=new File(ctx.getFilesDir(),"antt-catalog-source.txt");
  var catalogSource=sourceFile.isFile()?new String(Files.readAllBytes(sourceFile.toPath()),StandardCharsets.UTF_8).strip():NationalPlazaCatalog.JSON_URL;
  boolean teraserv=catalogSource.contains("teraserv.com.br")||rawCatalog.contains("\"pracas\":");
  var catalog=teraserv
   ?NationalTollCatalog.toPlazaCatalog(NationalTollCatalog.parseTeraserv(rawCatalog,Instant.now(),catalogSource).catalog())
   :NationalPlazaCatalog.parseOfficialSnapshot(rawCatalog,Instant.now());
  assertFalse("catálogo de praças vazio",catalog.plazas().isEmpty());
  var tariffSnapshot=new File(ctx.getFilesDir(),"teraserv-catalog.json");
  assertTrue("catálogo estruturado de tarifas ausente",tariffSnapshot.isFile());
  var tariffRaw=new String(Files.readAllBytes(tariffSnapshot.toPath()),StandardCharsets.UTF_8);
  var tariffSourceFile=new File(ctx.getFilesDir(),"teraserv-catalog-source.txt");
  var tariffSource=tariffSourceFile.isFile()?new String(Files.readAllBytes(tariffSourceFile.toPath()),StandardCharsets.UTF_8).strip():"https://www.teraserv.com.br/ferramentas/pedagios/pracas.json";
  var tariffCatalog=NationalTollCatalog.parseTeraserv(tariffRaw,Instant.now(),tariffSource).catalog();
  var officialTariffFile=new File(ctx.getFilesDir(),"riosp-tariffs.html");
  assertTrue("tabela oficial RioSP ausente",officialTariffFile.isFile());
  String officialTariff=new String(Files.readAllBytes(officialTariffFile.toPath()),StandardCharsets.UTF_8);
  var rioSpOverlay=OfficialRioSpTariffOverlay.apply(tariffCatalog,officialTariff,Instant.now());
  assertTrue("tabela oficial RioSP sem as praças esperadas",rioSpOverlay.tableTariffs().size()>=4);
  assertTrue("tabela oficial RioSP sem Moreira César",rioSpOverlay.tableTariffs().containsKey(6));
  tariffCatalog=rioSpOverlay.catalog();
  var tariffPlazas=NationalTollCatalog.toPlazaCatalog(tariffCatalog);
  assertFalse("catálogo estruturado de tarifas vazio",tariffPlazas.plazas().isEmpty());
  assertTrue("catálogo estruturado sem tarifa de automóvel",tariffCatalog.withCarTariff()>0);

  var report=new StringBuilder();
  report.append("STATUS ROUTE_PLAZA_QA\n");
  report.append("ORIGEM Guaratinguetá - SP\n");
  report.append("DESTINO Osasco - SP\n");
  report.append("CATALOGO_FONTE ").append(catalogSource).append('\n');
  report.append("CATALOGO_BYTES ").append(rawCatalog.getBytes(StandardCharsets.UTF_8).length).append('\n');
  report.append("CATALOGO_TIPO ").append(teraserv?"TERASERV_ESTRUTURADO":"ANTT_OFICIAL").append('\n');
  report.append("CATALOGO_PRACAS ").append(catalog.plazas().size()).append('\n');
  report.append("CATALOGO_TARIFAS_FONTE ").append(tariffSource).append('\n');
  report.append("CATALOGO_TARIFAS ").append(tariffCatalog.tolls().size()).append(" praças, ").append(tariffCatalog.withCarTariff()).append(" com tarifa de automóvel\n");
  report.append("CATALOGO_RIOSP_OFICIAL_ATUALIZADAS ").append(rioSpOverlay.updated()).append('\n');

  try(var engine=new Valhalla(new File(ctx.getFilesDir(),"valhalla-test.json").getAbsolutePath())){
   var trip=LocalRoutingBridge.trip(1,origin,destination,engine::routeRaw,true);
   assertEquals(RouteWorkflow.Status.ROUTE_CANDIDATES,trip.outbound().status());
   assertEquals(RouteWorkflow.Status.ROUTE_CANDIDATES,trip.inbound().status());
   var idaGeometry=trip.outbound().alternatives().get(0);
   var voltaGeometry=trip.inbound().alternatives().get(0);
   assertFalse("a ida não trouxe rodovias dos passos",idaGeometry.roads().isEmpty());
   assertFalse("a volta não trouxe rodovias dos passos",voltaGeometry.roads().isEmpty());
   report.append("IDA RODOVIAS ").append(String.join(", ",idaGeometry.roads())).append('\n');
   report.append("VOLTA RODOVIAS ").append(String.join(", ",voltaGeometry.roads())).append('\n');
   report.append("TOOL_EVIDENCE ARGOS | Valhalla local | chamadas=2 | ida_pontos=").append(idaGeometry.points().size()).append(" | volta_pontos=").append(voltaGeometry.points().size()).append('\n');
   report.append("TOOL_EVIDENCE ATLAS | catálogo estruturado | fonte=").append(catalogSource).append(" | leitor=RoutingClient.Json+CSV | registros=").append(catalog.plazas().size()).append('\n');
   var ida=RouteCorridor.discoverPhysical(idaGeometry,catalog,DATE,150);
   var volta=RouteCorridor.discoverPhysical(voltaGeometry,catalog,DATE,150);
   int idaCount=writeLeg(report,"IDA",ida);
   int voltaCount=writeLeg(report,"VOLTA",volta);
   assertTrue("nenhuma praça encontrada na ida",idaCount>0);
   assertTrue("nenhuma praça encontrada na volta",voltaCount>0);
   report.append("STATUS ROUTE_PLAZA_PHYSICAL_100\n");

   var lorena=point("Lorena","SP",-22.7309,-45.1246);
   var saoPaulo=point("São Paulo","SP",-23.5505,-46.6333);
   var localSnapshot=new File(ctx.getFilesDir(),NationalCatalogStorage.FILE_NAME);
   NationalCatalogStorage.writeAtomically(localSnapshot.toPath(),tariffCatalog);
   var storedCatalog=NationalCatalogStorage.load(localSnapshot.toPath());
   assertEquals("catálogo salvo localmente não foi recarregado",tariffCatalog.tolls().size(),storedCatalog.tolls().size());

   var simulation=simulateStoredRoute(report,2,"LORENA_SAO_PAULO",lorena,saoPaulo,engine,storedCatalog);
   assertEquals("a simulação local não retornou as quatro praças da Dutra",4,simulation.physical().size());
   assertTrue("Moreira César ausente do banco local",hasPlaza(simulation,"moreira césar"));
   assertTrue("Jacareí ausente do banco local",hasPlaza(simulation,"jacareí"));
   assertTrue("Guararema ausente do banco local",hasPlaza(simulation,"guararema"));
   assertTrue("Arujá ausente do banco local",hasPlaza(simulation,"arujá"));
   var saoPauloGeometry=LocalRoutingBridge.trip(2,lorena,saoPaulo,engine::routeRaw,false).outbound().alternatives().get(0);
   if(simulation.physicalWithoutCarTariff()>0)
    assertFalse("tarifas pendentes devem bloquear o total",TollRouteSimulator.assess(saoPauloGeometry,simulation,storedCatalog,DATE).readyForFixedTotal());
   BigDecimal confirmedSum=simulation.physical().stream()
    .filter(p->TollRouteSimulator.hasLocalRoadEvidence(saoPauloGeometry,p))
    .map(p->p.toll().verifiedTariff(1,DATE)).filter(Objects::nonNull).reduce(BigDecimal.ZERO,BigDecimal::add);
   assertEquals("subtotal inclui passagem sem evidência local",0,confirmedSum.compareTo(simulation.physicalTotal()));
   report.append("STATUS PONTO_ROTA_LOCAL_DB_LORENA_SAO_PAULO_OK\n");

   // Simulações de ida entre centros municipais: todas usam exclusivamente o catálogo já salvo no aparelho.
   simulateStoredRoute(report,3,"LORENA_SANTOS",lorena,point("Santos","SP",-23.9608,-46.3336),engine,storedCatalog);
   // Exercise the same bundled catalog used on a fresh install, in both directions.
   NationalTollCatalog.Catalog bundled;
   try(InputStream in=ctx.getAssets().open(NationalCatalogStorage.FILE_NAME);ByteArrayOutputStream bytes=new ByteArrayOutputStream()){
    byte[] buffer=new byte[8192];int read;while((read=in.read(buffer))!=-1)bytes.write(buffer,0,read);
    bundled=NationalTollCatalog.decode(bytes.toString(StandardCharsets.UTF_8.name()));
   }
   try(InputStream artesp=ctx.getAssets().open("artesp-locais-v1.tsv");
       InputStream nova=ctx.getAssets().open("nova381-pedagios-2026-12-17.json")){
    bundled=BundledCatalog.apply(bundled,OfficialArtespLocations.parse(new String(artesp.readAllBytes(),StandardCharsets.UTF_8)),
     new String(nova.readAllBytes(),StandardCharsets.UTF_8));
   }
   assertFalse("catálogo embarcado vazio",bundled.tolls().isEmpty());
   var santos=point("Santos","SP",-23.9608,-46.3336);
   var santosTrip=LocalRoutingBridge.trip(7,lorena,santos,engine::routeRaw,true);
   assertEquals(RouteWorkflow.Status.ROUTE_CANDIDATES,santosTrip.outbound().status());
   assertEquals(RouteWorkflow.Status.ROUTE_CANDIDATES,santosTrip.inbound().status());
   for(var leg:List.of(santosTrip.outbound(),santosTrip.inbound())){
    String label=leg==santosTrip.outbound()?"IDA":"VOLTA";
    var g=leg.alternatives().get(0);
    assertFalse("rodovias ausentes "+label,g.roads().isEmpty());
    var assessment=TollRouteSimulator.simulateAndAssess(g,bundled,DATE);
    var santosSimulation=assessment.simulation();
    assertEquals("praças físicas Lorena/Santos "+label,4,santosSimulation.physical().size());
    assertEquals("subtotal físico "+label,0,new BigDecimal("34.30").compareTo(santosSimulation.physicalTotal()));
    assertEquals("Free Flow Anchieta "+label,0,new BigDecimal("20.30").compareTo(santosSimulation.fixedFreeFlowTotal()));
    assertEquals("uma passagem Siga Fácil "+label,1,santosSimulation.freeFlow().stream()
     .filter(p->p.toll().id().startsWith("ecovias-siga-facil-2026-")).count());
    assertEquals("Rodoanel Leste/Sul "+label,2,RodoanelSpmarSections.estimate(g,DATE).size());
    assertFalse("alças pendentes não podem liberar total fixo "+label,assessment.readyForFixedTotal());
    report.append("PONTO_ROTA_SANTOS_EMBARCADO ").append(label).append('\n')
     .append(RouteTollPlanner.describe(g,bundled,DATE)).append('\n');
    var missing=TollRouteSimulator.unlocatedOnRoads(g,bundled);
    if(!missing.isEmpty())assertFalse("pontos sem posição liberados "+label,TollRouteSimulator.simulateAndAssess(g,bundled,DATE).readyForFixedTotal());
   }
   var bh=point("Belo Horizonte","MG",-19.9208,-43.9378);
   var bhTrip=LocalRoutingBridge.trip(8,lorena,bh,engine::routeRaw,true);
   assertEquals(RouteWorkflow.Status.ROUTE_CANDIDATES,bhTrip.outbound().status());
   assertEquals(RouteWorkflow.Status.ROUTE_CANDIDATES,bhTrip.inbound().status());
   var expectedBh=Set.of("eprsm-pp03","fernao-p4","fernao-p5","fernao-p6","fernao-p7","fernao-p8");
   for(var leg:List.of(bhTrip.outbound(),bhTrip.inbound())){
    String label=leg==bhTrip.outbound()?"IDA":"VOLTA";
    var g=leg.alternatives().get(0);
    var assessment=TollRouteSimulator.simulateAndAssess(g,bundled,DATE);
    var sim=assessment.simulation();
    assertEquals("praças Lorena/BH "+label,expectedBh,new HashSet<>(sim.physical().stream().map(p->p.toll().id()).toList()));
    assertEquals("sem duplicidade "+label,6,sim.physical().size());
    assertEquals("subtotal físico "+label,0,new BigDecimal("29.10").compareTo(sim.physicalTotal()));
    assertTrue("Free Flow inesperado "+label,sim.freeFlow().isEmpty());
    assertEquals("fechamento coerente "+label,assessment.blockers().isEmpty(),assessment.readyForFixedTotal());
    report.append("PONTO_ROTA_BH_EMBARCADO ").append(label).append('\n')
     .append(RouteTollPlanner.describe(g,bundled,DATE)).append('\n');
   }
   simulateStoredRoute(report,4,"LORENA_POCOS_DE_CALDAS",lorena,point("Poços de Caldas","MG",-21.7875,-46.5614),engine,storedCatalog);
   simulateStoredRoute(report,5,"LORENA_JUIZ_DE_FORA",lorena,point("Juiz de Fora","MG",-21.7642,-43.3503),engine,storedCatalog);
   simulateStoredRoute(report,6,"LORENA_VITORIA_ES",lorena,point("Vitória","ES",-20.3155,-40.3128),engine,storedCatalog);
   report.append("STATUS PONTO_ROTA_LOCAL_DB_QUATRO_ROTAS_EXECUTADAS\n");
  }

  Files.write(new File(ctx.getFilesDir(),"rota-pracas.txt").toPath(),
   report.toString().getBytes(StandardCharsets.UTF_8));
  System.out.println(report);
 }
}
