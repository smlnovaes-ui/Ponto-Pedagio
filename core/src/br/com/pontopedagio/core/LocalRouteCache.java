package br.com.pontopedagio.core;

import java.util.*;

/** Reviewed, locally generated route snapshots. Only exact city/UF pairs are eligible. */
public final class LocalRouteCache {
 private LocalRouteCache(){}
 public interface Reader {String read(String path) throws java.io.IOException;}
 private record Leg(String origin,String destination,GeoRouteMatcher.Coordinate a,GeoRouteMatcher.Coordinate b,String file){}
 private static String key(String s){return StatementGeography.normalize(s);}
 private static Optional<Leg> leg(String index,String origin,String destination){
  if(index==null||index.length()>500000)return Optional.empty();
  Leg found=null;
  for(String line:index.split("\\R")){
   if(line.isBlank()||line.startsWith("#"))continue;
   String[] f=line.split("\t",-1);
   if(f.length!=7||!f[6].matches("[a-z0-9_-]+\\.json"))continue;
   if(!key(f[0]).equals(key(origin))||!key(f[1]).equals(key(destination)))continue;
   try{
    var l=new Leg(f[0],f[1],new GeoRouteMatcher.Coordinate(Double.parseDouble(f[2]),Double.parseDouble(f[3])),
     new GeoRouteMatcher.Coordinate(Double.parseDouble(f[4]),Double.parseDouble(f[5])),f[6]);
    if(found!=null)return Optional.empty();found=l;
   }catch(RuntimeException ignored){}
  }
  return Optional.ofNullable(found);
 }
 /** Exact cache file for a public city pair, used to bind reviewed reference results to geometry. */
 public static Optional<String> legFile(String index,String origin,String destination){
  return leg(index,origin,destination).map(l->"route-cache/"+l.file());
 }
 public static Optional<RouteWorkflow.RoundTrip> roundTrip(String origin,String destination,Reader reader){
  try{
   String index=reader.read("route-cache/index.tsv");
   var ida=leg(index,origin,destination);var volta=leg(index,destination,origin);
   if(ida.isEmpty()||volta.isEmpty())return Optional.empty();
   var a=load(ida.get(),reader);var b=load(volta.get(),reader);
   return a.isPresent()&&b.isPresent()?Optional.of(new RouteWorkflow.RoundTrip(a.get(),b.get())):Optional.empty();
  }catch(java.io.IOException|RuntimeException ex){return Optional.empty();}
 }
 private static Optional<RouteWorkflow.Outcome> load(Leg leg,Reader reader)throws java.io.IOException{
  var parsed=RoutingClient.parse(reader.read("route-cache/"+leg.file()),leg.a(),leg.b());
  if(parsed.status()!=RoutingClient.Status.CANDIDATES)return Optional.empty();
  return Optional.of(new RouteWorkflow.Outcome(0,RouteWorkflow.Status.ROUTE_CANDIDATES,parsed.routes(),
   "Rota local armazenada. Confira a data da geometria e as tarifas."));
 }
}
