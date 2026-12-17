package br.com.pontopedagio.core;
import java.net.URI;
import java.util.*;
public class LocalRouteCacheTest {
 static void ok(boolean b){if(!b)throw new AssertionError();}
 static String escape(String s){return s.replace("\\","\\\\").replace("\"","\\\"");}
 public static void main(String[] args)throws Exception{
  ok(RoutingEndpoint.baseAllowed(URI.create("http://127.0.0.1:8765")));
  ok(RoutingEndpoint.baseAllowed(URI.create("https://example.org")));
  for(String s:List.of("http://example.org:8765","http://127.0.0.1.evil.org:8765","http://127.0.0.1",
    "http://127.0.0.1@evil.org:8765","https://user:pass@example.org","https://example.org?x=1"))
   ok(!RoutingEndpoint.baseAllowed(URI.create(s)));
  ok(OpenRouting.request(URI.create("http://127.0.0.1:8765"),new GeoRouteMatcher.Coordinate(-22,-45),
   new GeoRouteMatcher.Coordinate(-22,-44.99)).getHost().equals("127.0.0.1"));
  String forward=LocalRoutingBridgeTest.encode(-22000000,-45000000,0,10000);
  String backward=LocalRoutingBridgeTest.encode(-22000000,-44990000,0,-10000);
  String prefix="{\"code\":\"Ok\",\"routes\":[{\"distance\":1030,\"duration\":80,\"geometry\":\"";
  var files=new HashMap<String,String>();
  files.put("route-cache/index.tsv","A/SP\tB/SP\t-22\t-45\t-22\t-44.99\ta.json\nB/SP\tA/SP\t-22\t-44.99\t-22\t-45\tb.json\n");
  files.put("route-cache/a.json",prefix+escape(forward)+"\"}]}");
  files.put("route-cache/b.json",prefix+escape(backward)+"\"}]}");
  ok(LocalRouteCache.roundTrip("A/SP","B/SP",files::get).isPresent());
  ok(LocalRouteCache.roundTrip("A/SP","C/SP",files::get).isEmpty());
  files.put("route-cache/b.json","{}");
  ok(LocalRouteCache.roundTrip("A/SP","B/SP",files::get).isEmpty());
  System.out.println("Cache local e endpoints verificados");
 }
}
