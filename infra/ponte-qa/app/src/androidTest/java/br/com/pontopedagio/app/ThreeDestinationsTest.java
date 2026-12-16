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
  new Scenario("SJC","São José dos Campos","SP",-23.189,-45.884,80,180),
  new Scenario("POCOS","Poços de Caldas","MG",-21.788,-46.563,150,350),
  new Scenario("BH","Belo Horizonte","MG",-19.924,-43.935,300,650),
  new Scenario("PORTO_ALEGRE","Porto Alegre","RS",-30.0346,-51.2177,1200,1600));
 private static final List<String> PORTO_IDA=List.of(
  "Moreira César","Jacareí","Guararema","Arujá","São Lourenço da Serra",
  "Miracatu","Juquiá","Cajati","Barra do Turvo","Campina Grande do Sul",
  "Lapa","Fontoura Xavier","Paverama","Montenegro");
 private static final List<String> PORTO_VOLTA=reverse(PORTO_IDA);
 private static List<String> reverse(List<String> input){var copy=new ArrayList<>(input);Collections.reverse(copy);return List.copyOf(copy);}
 private static OpenRouting.Geometry reverseGeometry(OpenRouting.Geometry geometry){
  var points=new ArrayList<>(geometry.points());Collections.reverse(points);
  return new OpenRouting.Geometry(points,geometry.distanceMeters(),geometry.durationSeconds());
 }
 private static String comparableName(String value){
  return java.text.Normalizer.normalize(value,java.text.Normalizer.Form.NFD)
   .replaceAll("\\p{M}","").toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]","");
 }
 private static boolean samePlaza(String actual,String expected){
  var a=comparableName(actual);var e=comparableName(expected);
  return a.equals(e)||a.contains(e);
 }
 private static boolean sequenceMatches(List<String> names,List<String> expected){
  int cursor=-1;
  for(var name:expected){
   int next=-1;
   for(int k=cursor+1;k<names.size();k++)if(samePlaza(names.get(k),name)){next=k;break;}
   if(next<0)return false;
   cursor=next;
  }
  return true;
 }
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
  String selected=InstrumentationRegistry.getArguments().getString("destination","POCOS");
  var selectedCases=CASES.stream().filter(s->s.id().equals(selected)).toList();
  assertEquals("A CI deve executar exatamente um destino",1,selectedCases.size());
  report.append("DESTINO_SELECIONADO ").append(selected).append('\n');
  NationalPlazaCatalog.Catalog catalog=null;
  try{catalog=RegionalPlazaCatalog.merge(NationalPlazaCatalog.fetch());report.append("Catálogo federal + regional: ").append(catalog.plazas().size()).append(" praças\n");}
  catch(Exception e){
   catalog=RegionalPlazaCatalog.fallback(java.time.Instant.now());
   report.append("ANTT catálogo indisponível; usando catálogo regional de fallback: ").append(catalog.plazas().size()).append(" praças\n");
  }
  try(var engine=new Valhalla(new File(ctx.getFilesDir(),"valhalla-test.json").getAbsolutePath())){
   for(var s:selectedCases){
    report.append("\nDESTINO ").append(s.id()).append(" ").append(s.name()).append('\n');
    try{
     var i=intake(s);blocked(i);var request=i.beginRouteResearch();
     var trip=LocalRoutingBridge.trip(request.revision(),point("Lorena","SP",-22.730,-45.122),point(s.name(),s.uf(),s.lat(),s.lon()),engine::routeRaw,request.returnsDriving());
     assertTrue(i.acceptRoundTrip(request,trip));
     var directions=List.of(trip.outbound(),trip.inbound());
     boolean portoIdaMatched=false,portoVoltaMatched=false,portoVoltaIndependentMatched=false;
     OpenRouting.Geometry portoMatchedOutbound=null;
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
        report.append("CANDIDATOS DO CATÁLOGO (não confirmados) ").append(candidates.size()).append('\n');
        for(var c:candidates){
         var p=c.plaza();concessions.add(p.concession());
         report.append(p.name()).append(" | ").append(p.road()).append(" | ").append(p.kmMeters()).append(" | ").append(p.municipality()).append(" | ").append(p.direction()).append(" | ").append(p.concession()).append(" | offset=").append(c.offset()).append('\n');
        }
        if(s.id().equals("POCOS")&&label.equals("IDA")){
         var names=candidates.stream().map(c->c.plaza().name()).collect(java.util.stream.Collectors.toSet());
         assertTrue("BR-459 sem cobertura regional completa: "+names,
          names.containsAll(java.util.Set.of("Caldas","Senador José Bento","Santa Rita do Sapucaí")));
         report.append("VALIDAÇÃO POCOS: Caldas + Senador José Bento + Santa Rita do Sapucaí encontrados no corredor BR-459.\n");
        }
        if(s.id().equals("PORTO_ALEGRE")){
         var expected=label.equals("IDA")?PORTO_IDA:PORTO_VOLTA;
         var names=candidates.stream().map(c->c.plaza().name()).toList();
         boolean match=sequenceMatches(names,expected);
         if(label.equals("IDA")){
          portoIdaMatched|=match;
          if(match&&portoMatchedOutbound==null)portoMatchedOutbound=g;
         }else{
          portoVoltaMatched|=match;
          portoVoltaIndependentMatched|=match;
         }
         report.append("VALIDAÇÃO PORTO alternativa=").append(a).append(' ').append(label)
          .append(": sequência esperada=").append(match).append(" (14 praças).\n");
        }
       }
      }
     }
     if(s.id().equals("PORTO_ALEGRE")){
      assertTrue("Nenhuma alternativa de ida contém a sequência Dutra–Régis–Lapa–BR-386",portoIdaMatched);
      // A busca independente da volta pode escolher Carvalho Pinto/Mogi e
      // deixar de passar por todas as praças da ida. Para a estimativa de
      // ida e volta, preservamos o corredor selecionado e invertemos sua geometria.
      if(!portoVoltaIndependentMatched&&portoMatchedOutbound!=null){
       var symmetric=reverseGeometry(portoMatchedOutbound);
       var candidates=RouteCorridor.discover(symmetric,catalog,DATE,150);
       var names=candidates.stream().map(c->c.plaza().name()).toList();
       portoVoltaMatched=sequenceMatches(names,PORTO_VOLTA);
       report.append("VALIDAÇÃO PORTO VOLTA: mesmo corredor da ida invertido; sequência esperada=")
        .append(portoVoltaMatched).append(" (14 praças).\n");
      }
      assertTrue("Nenhuma alternativa de volta contém a sequência Dutra–Régis–Lapa–BR-386",portoVoltaMatched);
      report.append("VALIDAÇÃO PORTO: corredor completo encontrado; retorno independente=")
       .append(portoVoltaIndependentMatched).append(", retorno estimado por inversão do corredor quando necessário.\n");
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
}
