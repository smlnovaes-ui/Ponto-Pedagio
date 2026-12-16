package br.com.pontopedagio.app;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import br.com.pontopedagio.core.*;
import com.valhalla.valhalla.Valhalla;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.time.*;
import java.util.*;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class ThreeDestinationsTest {
 private record Scenario(String id,String name,String uf,double lat,double lon,double minKm,double maxKm){}
 private static final LocalDate DATE=LocalDate.of(2026,12,3);
 private static final List<Scenario> CASES=List.of(
  new Scenario("BH","Belo Horizonte","MG",-19.924,-43.935,300,650),
  new Scenario("VITORIA","Vitória","ES",-20.3155,-40.3128,500,950),
  new Scenario("PORTO_ALEGRE","Porto Alegre","RS",-30.0346,-51.2177,900,1800));
 private static AddressResolver.Result point(String name,String uf,double lat,double lon){
  return new AddressResolver.Result(AddressResolver.Status.UNIQUE,List.of(new AddressResolver.Entry("Ponto de QA "+name,name,uf,new GeoRouteMatcher.Coordinate(lat,lon),"Coordenada de teste; não geocodificação de endereço")));
 }
 private static Intake intake(Scenario s){
  var i=new Intake();
  i.answer(Nexus.Field.APPOINTMENT,"Empresa: QA Ponto Pedágio\nCIA: QA\nAss: QA-"+s.id()+"\nData: 03/12/2026\nAceite: 08:00\nVeículo: Teste QA\nPlaca: QA\nOrigem: Lorena - SP\nDestino: "+s.name()+" - "+s.uf());
  i.answer(Nexus.Field.REVIEW,"Confirmar dados");
  // Exercise the actual questionnaire; do not assume order of optional questions.
  for(int n=0;n<20;n++){
   var q=i.next().question();if(q==null)break;
   String response=switch(q.field()){
    case DOCUMENT -> "Não tenho";
    case DATE -> "2026-12-03";
    case VEHICLE -> "Carro QA ABC1D23";
    case CATEGORY -> "Passeio (2 eixos)";
    case RETURN -> "Dirigindo";
    case DEPARTURE -> "08:30";
    case ROUTE -> "Não lembro";
    case RETURN_ROUTE -> "Sim";
    case RETURN_TIME -> "19:00";
    case STAY -> "30";
    default -> null;
   };
   if(response==null)break;
   if(q.field()==Nexus.Field.ROUTE)i.unknown(q.field());else i.answer(q.field(),response);
  }
  assertEquals("Não tenho",i.value(Nexus.Field.DOCUMENT));assertEquals("Dirigindo",i.value(Nexus.Field.RETURN));return i;
 }
 private static void blocked(Intake i){try{i.reportPreview();fail("emissão sem auditoria");}catch(IllegalStateException expected){}}
 @Test public void threeRealLocalRoutes() throws Exception {
  var ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
  var report=new StringBuilder("QA sintético; coordenadas de referência; nenhuma transação real.\n");
  var failures=new ArrayList<String>();var concessions=new LinkedHashSet<String>();
  NationalPlazaCatalog.Catalog catalog=null;
  try{catalog=NationalPlazaCatalog.fetch();report.append("ANTT catálogo: ").append(catalog.plazas().size()).append(" praças\n");}
  catch(Exception e){report.append("ANTT catálogo indisponível: ").append(e).append('\n');}
  try(var engine=new Valhalla(new File(ctx.getFilesDir(),"valhalla-test.json").getAbsolutePath())){
   for(var s:CASES){
    report.append("\nDESTINO ").append(s.id()).append(" ").append(s.name()).append('\n');
    try{
     var i=intake(s);blocked(i);var request=i.beginRouteResearch();
     var trip=LocalRoutingBridge.trip(request.revision(),point("Lorena","SP",-22.730,-45.122),point(s.name(),s.uf(),s.lat(),s.lon()),engine::routeRaw,request.returnsDriving());
     assertTrue(i.acceptRoundTrip(request,trip));
     var directions=List.of(trip.outbound(),trip.inbound());
     for(int j=0;j<directions.size();j++){
      var out=directions.get(j);String label=j==0?"IDA":"VOLTA";
      report.append(label).append(" ").append(out.status()).append(" alternativas=").append(out.alternatives().size()).append(" ").append(out.message()).append('\n');
      assertEquals(label,RouteWorkflow.Status.ROUTE_CANDIDATES,out.status());
      int a=0;for(var g:out.alternatives()){
       double km=g.distanceMeters()/1000;
       report.append(label).append(" alternativa=").append(++a).append(" km=").append(km).append(" min=").append(g.durationSeconds()/60).append('\n');
       assertTrue("distância incompatível",km>=s.minKm()&&km<=s.maxKm());
       if(catalog!=null){
        var candidates=RouteCorridor.discover(g,catalog,DATE,150);
        report.append("CANDIDATOS ANTT (não confirmados) ").append(candidates.size()).append('\n');
        for(var c:candidates){
         var p=c.plaza();concessions.add(p.concession());
         report.append(p.name()).append(" | ").append(p.road()).append(" | ").append(p.kmMeters()).append(" | ").append(p.municipality()).append(" | ").append(p.direction()).append(" | ").append(p.concession()).append(" | offset=").append(c.offset()).append('\n');
        }
       }
      }
     }
     i.chooseRouteHypothesis(0);i.chooseReturnHypothesis(0);
     assertTrue(i.chosenRouteHypothesis().isPresent()&&i.chosenReturnHypothesis().isPresent());
     blocked(i);assertFalse(i.metrics().pdfGenerated());report.append("NEXUS: rotas vinculadas; PDF bloqueado sem evidência tarifária.\n");
    }catch(Exception|AssertionError e){failures.add(s.id()+": "+e);report.append("FALHA ").append(e).append('\n');}
   }
  }
  if(!concessions.isEmpty()){
   var ds=StatementInvestigation.discoverConcessions(concessions,StatementInvestigation.PUBLIC,null);
   for(var d:ds)report.append("PESQUISADOR ").append(d.concession()).append(" ").append(d.status()).append(" ").append(d.reason()).append('\n');
   var findings=TariffInvestigation.investigate(new StatementInvestigation.Result(List.of(),ds),SourceDiscovery::fetchTariff);
   for(var f:findings){
    report.append("FONTE ").append(f.link().url()).append(" candidatos=").append(f.candidates().size()).append(" ").append(f.reason()).append('\n');
   }
  }
  report.append("Tarifas candidatas não são tarifas homologadas; nenhuma emissão definitiva sem cobertura, sentido e vigência.\n");
  Files.write(new File(ctx.getFilesDir(),"tres-destinos.txt").toPath(),report.toString().getBytes(StandardCharsets.UTF_8));
  System.out.println(report);
  assertTrue(failures.toString(),failures.isEmpty());
 }

 @Test public void universalGuaratinguetaOsascoRoundTrip() throws Exception {
  var ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
  var i=new Intake();
  i.answer(Nexus.Field.APPOINTMENT,"Empresa: QA Ponto Pedágio\nCIA: QA\nAss: QA-GUARA-OSASCO\nData: 30/11/2026\nAceite: 11:46\nVeículo: Teste QA\nOrigem: coordenada pública Guaratinguetá\nDestino: coordenada pública Osasco");
  i.answer(Nexus.Field.REVIEW,"Confirmar dados");
  i.answer(Nexus.Field.DOCUMENT,"Não tenho");
  i.answer(Nexus.Field.VEHICLE,"Carro QA");
  i.answer(Nexus.Field.CATEGORY,"Passeio (2 eixos)");
  i.answer(Nexus.Field.RETURN,"Dirigindo");
  blocked(i);

  var origin=point("Guaratinguetá","SP",-22.8092638,-45.1927257);
  var destination=point("Osasco","SP",-23.5501009,-46.8173580);
  var request=i.beginRouteResearch();
  try(var engine=new Valhalla(new File(ctx.getFilesDir(),"valhalla-test.json").getAbsolutePath())){
   var trip=LocalRoutingBridge.trip(request.revision(),origin,destination,engine::routeRaw,true);
   assertTrue("ida e volta não foram aceitas",i.acceptRoundTrip(request,trip));
   assertEquals(RouteWorkflow.Status.ROUTE_CANDIDATES,trip.outbound().status());
   assertEquals(RouteWorkflow.Status.ROUTE_CANDIDATES,trip.inbound().status());
   assertFalse("a volta não foi recalculada",trip.outbound().alternatives().get(0).points().equals(trip.inbound().alternatives().get(0).points()));
   for(var leg:List.of(trip.outbound(),trip.inbound())){
    assertFalse("rota sem geometria",leg.alternatives().isEmpty());
    for(var geometry:leg.alternatives()){
     double km=geometry.distanceMeters()/1000;
     assertTrue("distância incompatível com Guaratinguetá–Osasco: "+km,km>=170&&km<=300);
     var catalog=NationalPlazaCatalog.fetch();
     assertFalse("nenhuma praça candidata encontrada no corredor",RouteCorridor.discover(geometry,catalog,LocalDate.of(2026,11,30),150).isEmpty());
     System.out.println("GUARA_OSASCO "+(geometry==leg.alternatives().get(0)?"perna":"alternativa")+" km="+km);
    }
   }
   i.chooseRouteHypothesis(0);i.chooseReturnHypothesis(0);
   assertTrue(i.chosenRouteHypothesis().isPresent());
   assertTrue(i.chosenReturnHypothesis().isPresent());
   blocked(i);
  }
 }
}
