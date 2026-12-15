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
public class MoreiraPdfTest {
 private static AddressResolver.Result point(String n,GeoRouteMatcher.Coordinate c){
  return new AddressResolver.Result(AddressResolver.Status.UNIQUE,List.of(new AddressResolver.Entry("Ponto QA "+n,n,"SP",c,"Coordenada de referência QA")));
 }
 private static void blocked(Intake i){try{i.reportPreview();fail("emissão sem auditoria");}catch(IllegalStateException expected){}}
 private static final Map<String,String> CAPTURE_FILES=Map.of(
  MoreiraRoundTrip.TABLE,"table.html",MoreiraRoundTrip.GEO,"geo.html",MoreiraRoundTrip.NOTICE,"notice.html",MoreiraRoundTrip.OPERATOR,"operator.html",MoreiraRoundTrip.ACT,"act.html");
 private static String capture(File dir,String name,String source)throws Exception{
  var manifest=new org.json.JSONObject(new String(Files.readAllBytes(new File(dir,"manifest.json").toPath()),StandardCharsets.UTF_8));
  if(!manifest.getBoolean("complete"))throw new IOException("Captura oficial incompleta");
  var entry=manifest.getJSONObject("documents").getJSONObject(name);
  byte[] bytes=Files.readAllBytes(new File(dir,name).toPath());
  var hex=new StringBuilder();for(byte b:java.security.MessageDigest.getInstance("SHA-256").digest(bytes))hex.append(String.format(Locale.ROOT,"%02x",b&255));String hash=hex.toString();
  if(!source.equals(entry.getString("url"))||bytes.length!=entry.getInt("bytes")||!hash.equals(entry.getString("sha256")))throw new IOException("Captura alterada: "+name);
  String contentType=entry.optString("content_type","").toLowerCase(Locale.ROOT);
  return new String(bytes,contentType.contains("iso-8859-1")?StandardCharsets.ISO_8859_1:StandardCharsets.UTF_8);
 }
 @Test public void reconstructedRoundTrip() throws Exception{
  var ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
  var log=new StringBuilder("QA sintético; sem extrato; coordenadas de referência.\n");
  boolean captured="capture".equals(InstrumentationRegistry.getArguments().getString("sourceMode"));
  File dir=new File(ctx.getFilesDir(),"official-capture");log.append("sourceMode=").append(captured?"CAPTURE_RUNNER":"LIVE_ANDROID").append('\n');
  try{
   var i=new Intake();
   i.answer(Nexus.Field.APPOINTMENT,"Empresa: QA Ponto Pedágio\nCIA: QA\nAss: QA-SJC\nData: 03/12/2026\nAceite: 08:00\nVeículo: Teste QA\nPlaca: QA\nOrigem: Lorena - SP\nDestino: São José dos Campos - SP");
   i.answer(Nexus.Field.REVIEW,"Confirmar dados");
   for(int n=0;n<20;n++){var q=i.next().question();if(q==null)break;String answer=switch(q.field()){
    case DOCUMENT -> "Não tenho";case DATE -> "2026-12-03";case VEHICLE -> "Carro QA ABC1D23";case CATEGORY -> MoreiraRoundTrip.CATEGORY;case RETURN -> "Dirigindo";case DEPARTURE -> "08:30";case ROUTE -> "Presidente Dutra";case RETURN_ROUTE -> "Sim";case RETURN_TIME -> "11:00";case STAY -> "30";default -> null;};
    if(answer==null)break;i.answer(q.field(),answer);
   }
   assertEquals("Não tenho",i.value(Nexus.Field.DOCUMENT));assertTrue(i.selectedPassages().isEmpty());blocked(i);
   NationalPlazaCatalog.Catalog cat=null;if(captured){String raw=capture(dir,"catalog.json",NationalPlazaCatalog.DIRECT_JSON_URL);var manifest=new org.json.JSONObject(new String(Files.readAllBytes(new File(dir,"manifest.json").toPath()),StandardCharsets.UTF_8));cat=NationalPlazaCatalog.parseOfficialJson(raw,Instant.parse(manifest.getString("captured_at")));log.append("Captura real do runner; não representa consulta ao vivo pelo Android.\n");}IOException catalogError=null;for(int attempt=0;attempt<3&&cat==null;attempt++){try{cat=NationalPlazaCatalog.fetch();}catch(IOException ex){catalogError=ex;log.append("ANTT tentativa ").append(attempt+1).append(": ").append(ex).append('\n');if(attempt<2)Thread.sleep(5000);}}if(cat==null)throw catalogError;log.append("ANTT: ").append(cat.plazas().size()).append(" praças\n");
   try(var engine=new Valhalla(new File(ctx.getFilesDir(),"valhalla-test.json").getAbsolutePath())){
    var req=i.beginRouteResearch();
    var trip=LocalRoutingBridge.trip(req.revision(),point("Lorena",MoreiraRoundTrip.LORENA),point("São José dos Campos",MoreiraRoundTrip.SJC),engine::routeRaw,req.returnsDriving());
    assertTrue(i.acceptRoundTrip(req,trip));assertEquals(RouteWorkflow.Status.ROUTE_CANDIDATES,trip.outbound().status());assertEquals(RouteWorkflow.Status.ROUTE_CANDIDATES,trip.inbound().status());
    i.chooseRouteHypothesis(0);i.chooseReturnHypothesis(0);
    var a=i.chosenRouteHypothesis().orElseThrow();var b=i.chosenReturnHypothesis().orElseThrow();
    log.append("Ida ").append(a.distanceMeters()).append(" volta ").append(b.distanceMeters()).append('\n');
    var proposal=MoreiraRoundTrip.research(i,cat,q->{String raw=engine.traceAttributesRaw(q);log.append("trace ").append(raw.length()).append(" bytes\n");return raw;},u->{
     if(captured){try{return capture(dir,CAPTURE_FILES.get(u),u);}catch(Exception e){throw new IOException("Captura não validada",e);}}
     IOException last=null;for(int k=0;k<3;k++){try{String h=MoreiraRoundTrip.https(u);log.append(u).append(" bytes=").append(h.length()).append('\n');return h;}catch(IOException e){last=e;}}
     throw last;
    });
    log.append(proposal.audit());assertEquals(2,proposal.rows().size());assertTrue(proposal.rows().stream().allMatch(r->r.gate().provenance()==ReportGate.Provenance.RECONSTRUCTED&&r.gate().officialCents()==1710));
    assertFalse(MoreiraRoundTrip.confirm(i,proposal,false,true));assertFalse(MoreiraRoundTrip.confirm(i,proposal,true,false));blocked(i);
    var cm=(android.net.ConnectivityManager)ctx.getSystemService(android.content.Context.CONNECTIVITY_SERVICE);var caps=cm.getNetworkCapabilities(cm.getActiveNetwork());boolean online=caps!=null&&caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    EmissionPolicy.requireOnline(online);assertTrue(MoreiraRoundTrip.confirm(i,proposal,true,online));assertTrue(i.selectedPassages().isEmpty());
    var preview=i.reportPreview();assertEquals(3420,preview.totalCents());assertTrue(preview.data().passages().stream().allMatch(r->r.gate().provenance()==ReportGate.Provenance.RECONSTRUCTED));
    byte[] pdf=i.reportPdf(i.approveReport(preview));assertTrue(pdf.length>1000);
    Files.write(new File(ctx.getFilesDir(),"moreira-qa.pdf").toPath(),pdf);
    log.append("PDF emitido 3420 centavos; 2 passagens reconstruídas, nenhuma transação fabricada.\n");
   }
  }catch(Exception|AssertionError e){log.append("FALHA: ").append(e).append('\n');throw e;}
  finally{Files.write(new File(ctx.getFilesDir(),"moreira-auditoria.txt").toPath(),log.toString().getBytes(StandardCharsets.UTF_8));System.out.println(log);}
 }
}
