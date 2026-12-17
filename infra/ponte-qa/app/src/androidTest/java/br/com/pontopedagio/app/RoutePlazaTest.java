package br.com.pontopedagio.app;

import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import br.com.pontopedagio.core.*;
import com.valhalla.valhalla.Valhalla;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import static org.junit.Assert.*;

/** QA da segunda fase: rota aprovada -> praças candidatas por perna. */
@RunWith(AndroidJUnit4.class)
public class RoutePlazaTest {
 private static final LocalDate DATE=LocalDate.of(2026,11,30);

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
  var tariffPlazas=NationalTollCatalog.toPlazaCatalog(tariffCatalog);
  assertFalse("catálogo estruturado de tarifas vazio",tariffPlazas.plazas().isEmpty());
  assertTrue("catálogo estruturado sem tarifa de automóvel",tariffCatalog.withTariff()>0);

  var report=new StringBuilder();
  report.append("STATUS ROUTE_PLAZA_QA\n");
  report.append("ORIGEM Guaratinguetá - SP\n");
  report.append("DESTINO Osasco - SP\n");
  report.append("CATALOGO_FONTE ").append(catalogSource).append('\n');
  report.append("CATALOGO_BYTES ").append(rawCatalog.getBytes(StandardCharsets.UTF_8).length).append('\n');
  report.append("CATALOGO_TIPO ").append(teraserv?"TERASERV_ESTRUTURADO":"ANTT_OFICIAL").append('\n');
  report.append("CATALOGO_PRACAS ").append(catalog.plazas().size()).append('\n');
  report.append("CATALOGO_TARIFAS_FONTE ").append(tariffSource).append('\n');
  report.append("CATALOGO_TARIFAS ").append(tariffCatalog.tolls().size()).append(" praças, ").append(tariffCatalog.withTariff()).append(" com tarifa\n");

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
   var lsp=LocalRoutingBridge.trip(2,lorena,saoPaulo,engine::routeRaw,true);
   assertEquals(RouteWorkflow.Status.ROUTE_CANDIDATES,lsp.outbound().status());
   assertEquals(RouteWorkflow.Status.ROUTE_CANDIDATES,lsp.inbound().status());
   var lspIda=RouteCorridor.discoverPhysical(lsp.outbound().alternatives().get(0),tariffPlazas,DATE,150);
   var lspVolta=RouteCorridor.discoverPhysical(lsp.inbound().alternatives().get(0),tariffPlazas,DATE,150);
   var lspIdaStats=writeTariffLeg(report,"LORENA_SP_IDA",lspIda,tariffCatalog.tolls());
   var lspVoltaStats=writeTariffLeg(report,"LORENA_SP_VOLTA",lspVolta,tariffCatalog.tolls());
   assertTrue("nenhuma praça encontrada Lorena → São Paulo",lspIdaStats.plazas()>0);
   assertTrue("nenhuma praça encontrada São Paulo → Lorena",lspVoltaStats.plazas()>0);
   assertTrue("sem tarifa de automóvel Lorena → São Paulo",lspIdaStats.withTariff()>0);
   assertTrue("sem tarifa de automóvel São Paulo → Lorena",lspVoltaStats.withTariff()>0);
   report.append("STATUS LORENA_SAO_PAULO_TARIFFS_OK\n");
  }

  Files.write(new File(ctx.getFilesDir(),"rota-pracas.txt").toPath(),
   report.toString().getBytes(StandardCharsets.UTF_8));
  System.out.println(report);
 }
}
