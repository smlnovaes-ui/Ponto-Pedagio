package br.com.pontopedagio.app;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import br.com.pontopedagio.core.*;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.util.List;

/** Bounded Moreira pilot. The native engine and tiles are provisioned by the QA variant. */
final class MoreiraAndroid implements AutoCloseable {
 private final AutoCloseable engine;
 private final Method route,trace;
 MoreiraAndroid(Context context)throws Exception{
  File config=new File(context.getFilesDir(),"valhalla-test.json");
  if(!config.isFile())throw new IOException("Mapas locais do piloto não instalados");
  Class<?> cls=Class.forName("com.valhalla.valhalla.Valhalla");
  route=cls.getMethod("routeRaw",String.class);trace=cls.getMethod("traceAttributesRaw",String.class);
  engine=(AutoCloseable)cls.getConstructor(String.class).newInstance(config.getAbsolutePath());
 }
 private static AddressResolver.Result point(String name,GeoRouteMatcher.Coordinate coord){
  return new AddressResolver.Result(AddressResolver.Status.UNIQUE,List.of(
   new AddressResolver.Entry("Ponto de referência "+name,name,"SP",coord,"Ponto de referência do piloto")));
 }
 RouteWorkflow.RoundTrip routes(Intake.RouteRequest request){
  return LocalRoutingBridge.trip(request.revision(),point("Lorena",MoreiraRoundTrip.LORENA),
   point("São José dos Campos",MoreiraRoundTrip.SJC),q->(String)route.invoke(engine,q),request.returnsDriving());
 }
 MoreiraRoundTrip.Proposal research(Intake i,Extractor.Statement statement,NationalPlazaCatalog.Catalog catalog,MoreiraRoundTrip.Transport source)throws Exception{
  return MoreiraRoundTrip.research(i,statement,catalog,q->(String)trace.invoke(engine,q),source);
 }
 static boolean online(Context context){
  var cm=context.getSystemService(ConnectivityManager.class);if(cm==null)return false;
  var network=cm.getActiveNetwork();if(network==null)return false;
  var cap=cm.getNetworkCapabilities(network);
  return cap!=null&&cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)&&cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
 }
 static ReportDocument.Approved approve(Intake i,ReportDocument.Preview preview,boolean online){
  EmissionPolicy.requireOnline(online);return i.approveReport(preview);
 }
 static byte[] issue(Intake i,ReportDocument.Approved approved,boolean online){
  EmissionPolicy.requireOnline(online);return i.reportPdf(approved);
 }
 @Override public void close()throws Exception{engine.close();}
}
