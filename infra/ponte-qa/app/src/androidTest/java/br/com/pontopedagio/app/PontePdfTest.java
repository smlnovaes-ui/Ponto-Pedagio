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
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class PontePdfTest {
 private static Intake intake(){
  var i=new Intake();
  i.answer(Nexus.Field.APPOINTMENT,"Empresa: QA Ponto Pedágio\nCIA: QA\nAss: QA-PONTE\nData: 03/12/2026\nAceite: 10:00\nVeículo: Teste QA\nPlaca: QA\nOrigem: Rio de Janeiro - coordenadas -22.903,-43.174\nDestino: Niterói - coordenadas -22.885,-43.105");
  i.answer(Nexus.Field.REVIEW,"Confirmar dados");i.answer(Nexus.Field.DOCUMENT,"Completo");i.answer(Nexus.Field.VEHICLE,"Carro QA ABC1D23");i.answer(Nexus.Field.CATEGORY,PonteEvidencePilot.CATEGORY);
  // Explicitly synthetic transaction, not evidence of anyone's travel.
  var stmt=ImportReview.parse("03/12/2026 11:00 CARRO ABC1D23 PEDAGIO NITEROI BR-101/RJ KM 322,230 6,55");
  assertEquals(1,stmt.transactions().size());i.tripEnd(LocalDate.of(2026,12,3));i.confirmImport(stmt,Set.of(stmt.transactions().get(0).id()),Set.of());return i;
 }
 private static void blocked(Intake i){try{i.reportPreview();fail("emissão sem auditoria");}catch(IllegalStateException expected){}}
 @Test public void actualRouteToPdf() throws Exception {
  var ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
  var config=new File(ctx.getFilesDir(),"valhalla-test.json");assertTrue(config.isFile());
  var i=intake();blocked(i);
  try(var engine=new Valhalla(config.getAbsolutePath())){
   var route=LocalRoutingBridge.search(PonteRouteAudit.RIO,PonteRouteAudit.NITEROI,engine::routeRaw);
   assertEquals(RoutingClient.Status.CANDIDATES,route.status());
   assertTrue("cruzamento oficial ausente",route.routes().stream().allMatch(PonteRouteAudit::passes));
   var reverse=LocalRoutingBridge.search(PonteRouteAudit.NITEROI,PonteRouteAudit.RIO,engine::routeRaw);
   assertEquals(RoutingClient.Status.CANDIDATES,reverse.status());
   assertTrue("sentido inverso não pode cobrar",reverse.routes().stream().noneMatch(PonteRouteAudit::passes));
   assertTrue(PonteRouteAudit.research(i,q->"{}",u->{throw new AssertionError("pesquisa sem rota");}).isEmpty());blocked(i);
   assertTrue(PonteRouteAudit.research(i,engine::routeRaw,u->"fonte indisponível").isEmpty());blocked(i);
   // HTTPS from the Android process. No cached markup, mocked tariff or external routing.
   var fetched=new HashMap<String,String>();
   var proposal=PonteRouteAudit.research(i,engine::routeRaw,u->{
    IOException last=null;
    for(int attempt=0;attempt<3;attempt++){
     try{String body=PonteEvidencePilot.https(u);fetched.put(u,body);return body;}
     catch(IOException e){last=e;}
    }
    throw new IOException("Falha na fonte "+u,last);
   }).orElseThrow(()->new AssertionError("Fontes oficiais não validadas: "+(fetched.size()==4?PonteEvidencePilot.diagnostic(fetched.get(PonteEvidencePilot.REGULATOR),fetched.get(PonteEvidencePilot.GEOGRAPHY),fetched.get(PonteEvidencePilot.OPERATOR),fetched.get(PonteEvidencePilot.HISTORY)):"rota ou aquisição pendente")));
   assertEquals(690,proposal.cents());assertFalse(PonteEvidencePilot.confirm(i,proposal,true,false));blocked(i);
   assertFalse(PonteEvidencePilot.confirm(i,proposal,false,true));blocked(i);
   var cm=(android.net.ConnectivityManager)ctx.getSystemService(android.content.Context.CONNECTIVITY_SERVICE);
   var caps=cm.getNetworkCapabilities(cm.getActiveNetwork());
   boolean online=caps!=null&&caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED);
   EmissionPolicy.requireOnline(online);
   assertTrue(PonteEvidencePilot.confirm(i,proposal,true,online));
   var preview=i.reportPreview();assertEquals(690,preview.totalCents());assertEquals(655,i.acceptedAudit().orElseThrow().debitCents());
   var audit=i.acceptedAudit().orElseThrow();
   var sources=audit.lines().stream().flatMap(line->line.evidence().stream()).map(Pesquisador.Evidence::url).collect(java.util.stream.Collectors.toSet());
   assertTrue(sources.contains(PonteEvidencePilot.REGULATOR));
   assertTrue(sources.contains(PonteEvidencePilot.OPERATOR));
   assertTrue(preview.data().passages().get(0).source().contains(PonteEvidencePilot.REGULATOR));
   assertTrue(preview.data().passages().get(0).source().contains(PonteEvidencePilot.OPERATOR));
   String html=ReportDocument.render(preview);
   assertFalse(html.contains("Fontes oficiais"));assertFalse(html.contains("https://"));assertFalse(html.contains("Finalidade:"));
   Files.write(new File(ctx.getFilesDir(),"ponte-auditoria-qa.txt").toPath(),("QA - atendimento simulado; sem solicitação de reembolso.\n"+String.join("\n",new TreeSet<>(sources))).getBytes(java.nio.charset.StandardCharsets.UTF_8));
   byte[] pdf=i.reportPdf(i.approveReport(preview));
   assertTrue(pdf.length>1000);
   Files.write(new File(ctx.getFilesDir(),"ponte-qa.pdf").toPath(),pdf);
   System.out.println("PONTE_QA: rota local, sentido, duas fontes, total 690 e PDF emitido; atendimento sintético.");
  }
 }
}
