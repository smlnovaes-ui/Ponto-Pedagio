package br.com.pontopedagio.core;
import java.util.*;
public class LocalRoutingBridgeTest{
 static int n;static void ok(boolean b){if(!b)throw new AssertionError(n);n++;}
 static String escape(String s){return s.replace("\\","\\\\").replace("\"","\\\"");}
 static String encode(long... values){var b=new StringBuilder();for(long v:values){long x=v<0?~(v<<1):v<<1;while(x>=32){b.append((char)(((x&31)|32)+63));x>>=5;}b.append((char)(x+63));}return b.toString();}
 public static void main(String[] args){
  var a=new GeoRouteMatcher.Coordinate(-22,-45);var b=new GeoRouteMatcher.Coordinate(-22,-44.99);
  String req=LocalRoutingBridge.request(a,b);
  ok(req.contains("\"costing\":\"auto\"")&&req.contains("\"shape_format\":\"polyline6\"")&&req.contains("\"alternates\":2"));
  var response="{\"code\":\"Ok\",\"routes\":[{\"geometry\":\""+escape(encode(-22000000,-45000000,0,10000))+"\",\"distance\":1030,\"duration\":80}]}";
  ok(LocalRoutingBridge.search(a,b,q->response).status()==RoutingClient.Status.CANDIDATES);
  var stepResponse="{\"code\":\"Ok\",\"routes\":[{\"geometry\":\""+escape(encode(-22000000,-45000000,0,10000))+"\",\"distance\":1030,\"duration\":80,\"legs\":[{\"steps\":[{\"geometry\":\""+escape(encode(-22000000,-45000000,0,10000))+"\",\"duration\":80,\"name\":\"Rodovia Presidente Dutra\",\"ref\":\"BR-116\"}]}]}]}";
  var stepResult=LocalRoutingBridge.search(a,b,q->stepResponse);
  ok(stepResult.routes().get(0).roads().equals(List.of("BR-116")));
  ok(stepResult.routes().get(0).steps().size()==1);
  ok(LocalRoutingBridge.search(b,a,q->response).status()==RoutingClient.Status.INVALID);
  ok(LocalRoutingBridge.search(a,b,q->{throw new java.io.IOException();}).status()==RoutingClient.Status.UNAVAILABLE);
  ok(LocalRoutingBridge.search(a,b,q->{throw new UnsatisfiedLinkError();}).status()==RoutingClient.Status.UNAVAILABLE);
  var unknown=new AddressResolver.Result(AddressResolver.Status.AMBIGUOUS,List.of());
  var from=new AddressResolver.Result(AddressResolver.Status.UNIQUE,List.of(new AddressResolver.Entry("Rua A","Cidade A","SP",a,"fixture")));
  var to=new AddressResolver.Result(AddressResolver.Status.UNIQUE,List.of(new AddressResolver.Entry("Rua B","Cidade B","SP",b,"fixture")));
  ok(LocalRoutingBridge.trip(7,from,unknown,q->{throw new AssertionError("não chamar motor");},true).outbound().status()==RouteWorkflow.Status.ADDRESS_PENDING);
  var trip=LocalRoutingBridge.trip(7,from,to,q->response,true);
  ok(trip.outbound().status()==RouteWorkflow.Status.ROUTE_CANDIDATES&&trip.inbound().status()==RouteWorkflow.Status.ROUTE_PENDING);
  ok(RouteWorkflow.current(trip.outbound(),8).status()==RouteWorkflow.Status.OBSOLETE);
  ok(LocalRoutingBridge.search(new GeoRouteMatcher.Coordinate(0,0),b,q->{throw new AssertionError();}).status()==RoutingClient.Status.INVALID);
  System.out.println(n+" verificações do contrato Valhalla local (fixture) aprovadas");
 }
}
