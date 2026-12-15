package br.com.pontopedagio.core;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import br.com.pontopedagio.core.*;
import com.valhalla.valhalla.Valhalla;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.*;
import java.time.LocalDateTime;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class MoreiraSnapshotPdfTest {
 private static AddressResolver.Result point(String n, GeoRouteMatcher.Coordinate c) {
  return new AddressResolver.Result(AddressResolver.Status.UNIQUE,
   List.of(new AddressResolver.Entry("Ponto QA "+n,n,"SP",c,"coordenada de referência QA")));
 }
 private static void blocked(Intake i) {
  try { i.reportPreview(); fail("PDF não pode ser emitido com evidência incompleta"); }
  catch (IllegalStateException expected) {}
 }
 private static String fixture() throws IOException {
  try (InputStream in=InstrumentationRegistry.getInstrumentation().getContext().getAssets()
      .open("snapshot/riosp-moreira-2026-12-14.txt")) {
   return new String(in.readAllBytes(), StandardCharsets.UTF_8);
  }
 }
 private static long tariff(String s) {
  assertTrue(s.contains("PLAZA=P06|Moreira César|km 86+900"));
  assertTrue(s.contains("CATEGORY=1|Automóvel, caminhonete e furgão|2 eixos"));
  assertTrue(s.contains("VALID_FROM=2026-09-01T00:00:00-03:00"));
  assertTrue(s.contains("SOURCE_1=https://www.gov.br/antt/"));
  assertTrue(s.contains("SOURCE_3=https://anttlegis.antt.gov.br/"));
  assertTrue(s.contains("SOURCE_4=https://rodovias.motiva.com.br/"));
  String[] p=s.lines().filter(x->x.startsWith("TARIFF_INTEGRAL=")).findFirst().orElseThrow().split("R\\$ ");
  return new java.math.BigDecimal(p[1].replace(',','.')).movePointRight(2).longValueExact();
 }
 private static double meters(GeoRouteMatcher.Coordinate a, GeoRouteMatcher.Coordinate b) { return Math.hypot((b.lon()-a.lon())*111195*Math.cos(Math.toRadians(a.lat())),(b.lat()-a.lat())*111195); }
 private static double pathMeters(List<GeoRouteMatcher.Coordinate> p) { double d=0; for(int k=1;k<p.size();k++) d+=meters(p.get(k-1),p.get(k)); return d; }
 private static ReportDocument.Passage row(String dir, long cents, LocalDateTime time) {
  var crossing = new Cartografo.Crossing(
   new Cartografo.Plaza("snapshot.P06","Moreira César","BR-116","SP","Pindamonhangaba",
    86900,"RioSP",Cartografo.Kind.CABINE,Cartografo.Charge.BOTH,
    "snapshot/riosp-moreira-2026-12-14.txt"),
   Cartografo.Direction.valueOf(dir), 65000, java.time.Duration.ofMinutes(40));
  var decision = new Association.Decision(Association.Status.COMPATIVEL,
    "Percurso confirmado no teste QA; sem transação de operadora");
  var gate = new ReportGate.Row("snapshot-"+dir,decision,true,
    ReportGate.Provenance.RECONSTRUCTED,cents);
  return new ReportDocument.Passage(gate,time,"BR-116 - Presidente Dutra","86,900",
    "Moreira César (Pindamonhangaba/SP)",
    "SNAPSHOT_OFFICIAL_EVIDENCE",MoreiraRoundTrip.DAY,MoreiraRoundTrip.DAY.plusDays(1));
 }
 @Test public void controlledOfficialSnapshotEmitsPdf() throws Exception {
  var ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
  var audit=new StringBuilder("QA controlado: linhas injetadas para testar EDITOR e valores; proximidade geográfica apenas, não prova de cobrança.\n");
  try {
   var i=new Intake();
   i.answer(Nexus.Field.APPOINTMENT,
    "Empresa: QA Ponto Pedágio\nCIA: QA\nAss: QA-SNAPSHOT\nData: 03/12/2026\nAceite: 08:00\nVeículo: Teste QA\nPlaca: QA\nOrigem: Lorena - SP\nDestino: São José dos Campos - SP");
   i.answer(Nexus.Field.REVIEW,"Confirmar dados");
   for(int n=0;n<20;n++) {
    var q=i.next().question(); if(q==null) break;
    String answer=switch(q.field()) {
     case DOCUMENT -> "Não tenho"; case DATE -> "2026-12-03";
     case VEHICLE -> "Carro QA ABC1D23"; case CATEGORY -> MoreiraRoundTrip.CATEGORY;
     case RETURN -> "Dirigindo"; case DEPARTURE -> "08:30";
     case ROUTE -> "Presidente Dutra"; case RETURN_ROUTE -> "Sim";
     case RETURN_TIME -> "11:00"; case STAY -> "30"; default -> null;
    };
    if(answer==null) break; i.answer(q.field(),answer);
   }
   assertTrue(i.selectedPassages().isEmpty()); blocked(i);
   try(var engine=new Valhalla(new File(ctx.getFilesDir(),"valhalla-test.json").getAbsolutePath())) {
    var req=i.beginRouteResearch();
    var trip=LocalRoutingBridge.trip(req.revision(),point("Lorena",MoreiraRoundTrip.LORENA),
      point("São José dos Campos",MoreiraRoundTrip.SJC),engine::routeRaw,req.returnsDriving());
    assertEquals(RouteWorkflow.Status.ROUTE_CANDIDATES,trip.outbound().status());
    assertEquals(RouteWorkflow.Status.ROUTE_CANDIDATES,trip.inbound().status());
    assertTrue(pathMeters(trip.outbound().alternatives().get(0).points())>100000);
    assertTrue(pathMeters(trip.inbound().alternatives().get(0).points())>100000);
    i.acceptRoundTrip(req,trip); i.chooseRouteHypothesis(0); i.chooseReturnHypothesis(0);
    var outbound=trip.outbound().alternatives().get(0).points(); var inbound=trip.inbound().alternatives().get(0).points();
    var p6=new GeoRouteMatcher.Coordinate(-22.930364,-45.360711);
    for(var leg:List.of(outbound,inbound)){double nearest=leg.stream().mapToDouble(c->meters(c,p6)).min().orElse(Double.MAX_VALUE);assertTrue("rota não se aproxima do corredor de referência: "+nearest,nearest<5000);}
   }
   long cents=tariff(fixture()); var rows=List.of(
    row("CRESCENTE",cents,LocalDateTime.of(2026,12,3,9,30)),
    row("DECRESCENTE",cents,LocalDateTime.of(2026,12,3,11,30)));
   assertFalse(i.acceptReconstruction(i.revision(),List.of()));
   assertTrue(i.acceptReconstruction(i.revision(),rows));
   var preview=i.reportPreview();
   assertEquals(3420,preview.totalCents()); assertEquals(2,preview.data().passages().size());
   assertTrue(preview.data().passages().stream().allMatch(x->x.gate().officialCents()==1710));
   byte[] pdf=i.reportPdf(i.approveReport(preview)); assertTrue(pdf.length>1000);
   Files.write(new File(ctx.getFilesDir(),"moreira-snapshot-qa.pdf").toPath(),pdf);
   audit.append("SNAPSHOT_FIXTURE; P06; duas linhas de teste; total=3420; pdf=").append(pdf.length).append(" bytes\n");
  } finally {
   Files.write(new File(ctx.getFilesDir(),"moreira-snapshot-auditoria.txt").toPath(),audit.toString().getBytes(StandardCharsets.UTF_8));
   System.out.println(audit);
  }
 }
}
