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
import java.util.*;
import static org.junit.Assert.*;

/** QA da fase atual: origem, destino e geometria real da rota, sem praças ou tarifas. */
@RunWith(AndroidJUnit4.class)
public class RouteOnlyTest {
 private static AddressResolver.Result point(String name,String uf,double lat,double lon){
  return new AddressResolver.Result(AddressResolver.Status.UNIQUE,
   List.of(new AddressResolver.Entry("Ponto de QA "+name,name,uf,
    new GeoRouteMatcher.Coordinate(lat,lon),"Coordenada pública de teste")));
 }

 private static void writeLeg(StringBuilder out,String label,OpenRouting.Geometry g){
  out.append(label).append(" DISTANCIA_KM ")
   .append(String.format(Locale.ROOT,"%.3f",g.distanceMeters()/1000.0)).append('\n');
  out.append(label).append(" DURACAO_MIN ")
   .append(String.format(Locale.ROOT,"%.1f",g.durationSeconds()/60.0)).append('\n');
  out.append(label).append(" PONTOS_GEOMETRIA ").append(g.points().size()).append('\n');
  for(int i=0;i<g.points().size();i++){
   var p=g.points().get(i);
   out.append(label).append(" PONTO ").append(i).append(' ')
    .append(String.format(Locale.ROOT,"%.6f;%.6f",p.lat(),p.lon())).append('\n');
  }
 }

 @Test public void calculatesOriginDestinationRouteOnly() throws Exception {
  var ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
  var origin=point("Guaratinguetá","SP",-22.8092638,-45.1927257);
  var destination=point("Osasco","SP",-23.5501009,-46.8173580);
  var report=new StringBuilder();
  report.append("STATUS ROUTE_ONLY_QA\n");
  report.append("ORIGEM Guaratinguetá - SP\n");
  report.append("DESTINO Osasco - SP\n");

  try(var engine=new Valhalla(new File(ctx.getFilesDir(),"valhalla-test.json").getAbsolutePath())){
   var trip=LocalRoutingBridge.trip(1,origin,destination,engine::routeRaw,true);
   assertEquals(RouteWorkflow.Status.ROUTE_CANDIDATES,trip.outbound().status());
   assertEquals(RouteWorkflow.Status.ROUTE_CANDIDATES,trip.inbound().status());
   assertFalse("ida sem rota",trip.outbound().alternatives().isEmpty());
   assertFalse("volta sem rota",trip.inbound().alternatives().isEmpty());

   var ida=trip.outbound().alternatives().get(0);
   var volta=trip.inbound().alternatives().get(0);
   assertTrue("distância da ida inválida",ida.distanceMeters()>0);
   assertTrue("distância da volta inválida",volta.distanceMeters()>0);
   assertTrue("a volta não foi calculada separadamente",
    !ida.points().equals(volta.points()));
   report.append("STATUS ROUTE_100\n");
   writeLeg(report,"IDA",ida);
   writeLeg(report,"VOLTA",volta);
  }

  Files.write(new File(ctx.getFilesDir(),"rota-only.txt").toPath(),
   report.toString().getBytes(StandardCharsets.UTF_8));
  System.out.println(report);
 }
}
