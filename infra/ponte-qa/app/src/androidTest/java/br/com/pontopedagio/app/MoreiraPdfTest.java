package br.com.pontopedagio.app;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import br.com.pontopedagio.core.*;
import org.junit.Test;
import org.junit.FixMethodOrder;
import org.junit.runners.MethodSorters;
import org.junit.runner.RunWith;
import java.time.*;
import java.util.*;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import static org.junit.Assert.*;
@RunWith(AndroidJUnit4.class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class MoreiraPdfTest {
 private static void shell(android.app.UiAutomation ui,String cmd)throws IOException{
  try(var in=new android.os.ParcelFileDescriptor.AutoCloseInputStream(ui.executeShellCommand(cmd))){
   var buf=new byte[128];while(in.read(buf)!=-1){}
  }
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
 @Test public void a_partialStatement() throws Exception {
  assertEquals("https://maps.google.com/?q=-23.1857,-45.8872",WhatsAppRadarService.secureMapLink("http://maps.google.com/?q=-23.1857,-45.8872"));
  assertEquals("https://maps.app.goo.gl/example",WhatsAppRadarService.secureMapLink("https://maps.app.goo.gl/example"));
  roundTrip("Parcial","partial",1);
 }
 @Test public void b_completeStatement() throws Exception {roundTrip("Completo","complete",2);}
 @Test public void c_withoutStatement() throws Exception {roundTrip("Não tenho","none",0);}
 private void roundTrip(String mode,String suffix,int count)throws Exception{
  var ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
  var log=new StringBuilder("Atendimento e extratos sintéticos; geometria real local; modo "+mode+".\n");
  boolean captured="capture".equals(InstrumentationRegistry.getArguments().getString("sourceMode"));
  File dir=new File(ctx.getFilesDir(),"official-capture");
  log.append("sourceMode=").append(captured?"CAPTURE_RUNNER":"LIVE_ANDROID").append('\n');
  try{
   var i=new Intake();
   i.answer(Nexus.Field.APPOINTMENT,"Empresa: QA\nCIA: QA\nAss: QA-SJC\nData: 03/12/2026\nAceite: 08:00\nOrigem: Lorena - SP\nDestino: São José dos Campos - SP");
   i.answer(Nexus.Field.REVIEW,"Confirmar dados");
   for(int n=0;n<25;n++){
    var q=i.next().question();if(q==null)break;
    String answer=switch(q.field()){
     case DOCUMENT->mode;case DATE->"2026-12-03";case VEHICLE->"Carro QA ABC1D23";
     case CATEGORY->MoreiraRoundTrip.CATEGORY;case RETURN->"Dirigindo";case DEPARTURE->"08:30";
     case ROUTE->"Presidente Dutra";case RETURN_ROUTE->"Sim";case RETURN_TIME->"11:00";case STAY->"30";
     default->null;};
    if(answer==null)break;i.answer(q.field(),answer);
   }
   assertEquals(mode,i.value(Nexus.Field.DOCUMENT));assertEquals("Dirigindo",i.value(Nexus.Field.RETURN));blocked(i);
   // Synthetic debits, deliberately different from the integral official tariff.
   String ida="03/12/2026 08:56 CARRO ABC1D23 PEDAGIO MOREIRA CÉSAR SUL 16,25";
   String volta="03/12/2026 11:39 CARRO ABC1D23 PEDAGIO MOREIRA CÉSAR NORTE 16,25";
   var full=ImportReview.parse(ida+"\n"+volta);
   var statement=ImportReview.parse(count==2?ida+"\n"+volta:count==1?ida:"");
   assertEquals(count,statement.transactions().size());
   if(count>0){
    Set<String> ids=new LinkedHashSet<>();statement.transactions().forEach(t->ids.add(t.id()));
    i.confirmImport(statement,ids,Set.of());
   }
   assertEquals(count,i.selectedPassages().size());
   NationalPlazaCatalog.Catalog catalog;
   if(captured){
    var manifest=new org.json.JSONObject(new String(Files.readAllBytes(new File(dir,"manifest.json").toPath()),StandardCharsets.UTF_8));
    catalog=NationalPlazaCatalog.parseOfficialJson(capture(dir,"catalog.json",NationalPlazaCatalog.DIRECT_JSON_URL),Instant.parse(manifest.getString("captured_at")));
   }else catalog=NationalPlazaCatalog.fetch();
   log.append("ANTT: ").append(catalog.plazas().size()).append(" praças\n");
   MoreiraRoundTrip.Transport transport=u->{
    if(!captured)return MoreiraRoundTrip.https(u);
    try{return capture(dir,CAPTURE_FILES.get(u),u);}catch(Exception e){throw new IOException("Captura não validada",e);}
   };
   try(var local=new MoreiraAndroid(ctx)){
    var request=i.beginRouteResearch();
    var routes=local.routes(request);
    assertTrue(i.acceptRoundTrip(request,routes));
    assertEquals(RouteWorkflow.Status.ROUTE_CANDIDATES,routes.outbound().status());
    assertEquals(RouteWorkflow.Status.ROUTE_CANDIDATES,routes.inbound().status());
    i.chooseRouteHypothesis(0);i.chooseReturnHypothesis(0);
    if(count==1){
     var omitted=new Extractor.Statement("",List.of(statement.transactions().get(0),full.transactions().get(1)),List.of());
     try{local.research(i,omitted,catalog,transport);fail("Passagem paga mas omitida não pode virar reconstruída");}
     catch(IllegalArgumentException expected){assertTrue(expected.getMessage().contains("não associada")||expected.getMessage().contains("não corresponde"));}
    }
    var proposal=local.research(i,statement,catalog,transport);
    log.append(proposal.audit());
    assertEquals(2,proposal.rows().size());
    assertEquals(count,proposal.rows().stream().filter(r->r.gate().provenance()==ReportGate.Provenance.EXTRACT_WITH_INFERRED_GEOGRAPHY).count());
    assertEquals(2-count,proposal.rows().stream().filter(r->r.gate().provenance()==ReportGate.Provenance.RECONSTRUCTED).count());
    assertEquals(2,proposal.rows().stream().map(r->r.gate().id()).distinct().count());
    for(var t:statement.transactions()){
     assertEquals(1625,t.debitCents());
     var matching=proposal.rows().stream().filter(r->r.gate().id().equals(t.id())).toList();
     assertEquals(1,matching.size());assertEquals(t.time(),matching.get(0).time());
    }
    assertFalse(MoreiraRoundTrip.confirm(i,proposal,true,false));blocked(i);
    assertFalse(MoreiraRoundTrip.confirm(i,proposal,false,true));blocked(i);
    assertTrue(MoreiraRoundTrip.confirm(i,proposal,true,MoreiraAndroid.online(ctx)));
    var preview=i.reportPreview();assertEquals(3420,preview.totalCents());
    try{MoreiraAndroid.approve(i,preview,false);fail("Aprovação offline");}catch(IllegalStateException expected){}
    var approved=MoreiraAndroid.approve(i,preview,MoreiraAndroid.online(ctx));
    try{MoreiraAndroid.issue(i,approved,false);fail("PDF emitido offline");}catch(IllegalStateException expected){}
    if(count==0&&"true".equals(InstrumentationRegistry.getArguments().getString("realOffline"))){
     var ui=InstrumentationRegistry.getInstrumentation().getUiAutomation();
     try{
      shell(ui,"cmd connectivity airplane-mode enable");shell(ui,"svc wifi disable");shell(ui,"svc data disable");
      long until=android.os.SystemClock.elapsedRealtime()+20000L;
      while(MoreiraAndroid.online(ctx)&&android.os.SystemClock.elapsedRealtime()<until)android.os.SystemClock.sleep(250);
      assertFalse("Emulador ainda tem rede validada após desligar rádio e Wi-Fi",MoreiraAndroid.online(ctx));
      try{MoreiraAndroid.issue(i,approved,MoreiraAndroid.online(ctx));fail("PDF emitido com a rede realmente desligada");}
      catch(IllegalStateException expected){log.append("rede_android_desligada=PDF_BLOQUEADO\n");}
     }finally{
      shell(ui,"cmd connectivity airplane-mode disable");shell(ui,"svc wifi enable");shell(ui,"svc data enable");
      long until=android.os.SystemClock.elapsedRealtime()+40000L;
      while(!MoreiraAndroid.online(ctx)&&android.os.SystemClock.elapsedRealtime()<until)android.os.SystemClock.sleep(500);
     }
    }

    var pdf=MoreiraAndroid.issue(i,approved,MoreiraAndroid.online(ctx));assertTrue(pdf.length>1000);
    Files.write(new File(ctx.getFilesDir(),"moreira-"+suffix+".pdf").toPath(),pdf);
    log.append("QA PASS "+suffix+" extrato="+count+" reconstruídas="+(2-count)+" total=3420 offline=bloqueado\n");
   }
  }catch(Exception|AssertionError e){log.append("FALHA: ").append(e).append('\n');throw e;}
  finally{Files.write(new File(ctx.getFilesDir(),"moreira-"+suffix+"-auditoria.txt").toPath(),log.toString().getBytes(StandardCharsets.UTF_8));System.out.println(log);}
 }
}
