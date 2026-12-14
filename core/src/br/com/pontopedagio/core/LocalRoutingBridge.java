package br.com.pontopedagio.core;
import java.util.*;
/** Offline engine contract; never declares route or toll evidence proven. */
public final class LocalRoutingBridge {
 private LocalRoutingBridge(){}
 public interface Engine {String route(String request)throws Exception;}
 public static String request(GeoRouteMatcher.Coordinate a,GeoRouteMatcher.Coordinate b){
  return "{\"locations\":[{\"lat\":"+a.lat()+",\"lon\":"+a.lon()+"},{\"lat\":"+b.lat()+",\"lon\":"+b.lon()+"}],\"costing\":\"auto\",\"format\":\"osrm\",\"shape_format\":\"polyline6\",\"alternates\":2,\"units\":\"kilometers\"}";
 }
 public static RoutingClient.Result search(GeoRouteMatcher.Coordinate a,GeoRouteMatcher.Coordinate b,Engine engine){
  if(!brazil(a)||!brazil(b))return new RoutingClient.Result(RoutingClient.Status.INVALID,List.of(),"Coordenadas fora da cobertura brasileira");
  try{return RoutingClient.parse(engine.route(request(a,b)),a,b);}
  catch(Exception|LinkageError e){return new RoutingClient.Result(RoutingClient.Status.UNAVAILABLE,List.of(),"Motor local ou mapas indisponíveis");}
 }
 private static boolean brazil(GeoRouteMatcher.Coordinate p){return p.lat()>=-34&&p.lat()<=6&&p.lon()>=-74&&p.lon()<=-28;}
 public static RouteWorkflow.RoundTrip trip(long revision,AddressResolver.Result a,AddressResolver.Result b,Engine engine,boolean returnDriving){
  if(a.status()!=AddressResolver.Status.UNIQUE||b.status()!=AddressResolver.Status.UNIQUE||a.candidates().size()!=1||b.candidates().size()!=1){
   var p=new RouteWorkflow.Outcome(revision,RouteWorkflow.Status.ADDRESS_PENDING,List.of(),"Endereço ausente ou ambíguo");return new RouteWorkflow.RoundTrip(p,p);
  }
  var x=a.candidates().get(0).point();var y=b.candidates().get(0).point();
  var ida=outcome(revision,search(x,y,engine));
  var volta=returnDriving?outcome(revision,search(y,x,engine)):new RouteWorkflow.Outcome(revision,RouteWorkflow.Status.ROUTE_PENDING,List.of(),"Retorno dirigindo não confirmado");
  return new RouteWorkflow.RoundTrip(ida,volta);
 }
 private static RouteWorkflow.Outcome outcome(long revision,RoutingClient.Result r){return new RouteWorkflow.Outcome(revision,r.status()==RoutingClient.Status.CANDIDATES?RouteWorkflow.Status.ROUTE_CANDIDATES:RouteWorkflow.Status.ROUTE_PENDING,r.routes(),r.reason());}
}
