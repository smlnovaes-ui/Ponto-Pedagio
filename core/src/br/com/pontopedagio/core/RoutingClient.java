package br.com.pontopedagio.core;
import java.net.URI;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
/** Bounded OSRM response adapter. No default endpoint, no automatic document/location upload. */
public final class RoutingClient {
 private RoutingClient(){}
 public interface Transport {String get(URI uri)throws IOException;}
 public enum Status { CANDIDATES, NO_ROUTE, UNAVAILABLE, INVALID }
 public record Result(Status status,List<OpenRouting.Geometry> routes,String reason){public Result{routes=List.copyOf(routes);}}
 public static Result alternatives(URI endpoint,GeoRouteMatcher.Coordinate origin,GeoRouteMatcher.Coordinate destination,Transport transport){
  URI uri=OpenRouting.request(endpoint,origin,destination);
  try{return parse(transport.get(uri),origin,destination);}catch(IOException e){return new Result(Status.UNAVAILABLE,List.of(),"Roteamento indisponível");}
 }
 public static String https(URI uri)throws IOException{
  if(!RoutingEndpoint.transportAllowed(uri))throw new IOException("Destino não autorizado");
  var c=(java.net.HttpURLConnection)uri.toURL().openConnection();
  c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(15000);c.setRequestProperty("Accept","application/json");c.setRequestProperty("User-Agent","PontoPedagio/0.0.48");
  try{if(c.getResponseCode()!=200)throw new IOException("Resposta HTTP não aceita");
   try(var in=c.getInputStream();var out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>4_000_000)throw new IOException("Resposta extensa");out.write(b,0,n);}return new String(out.toByteArray(),StandardCharsets.UTF_8);}
  }finally{c.disconnect();}
 }
 public static Result parse(String text,GeoRouteMatcher.Coordinate origin,GeoRouteMatcher.Coordinate destination){
  try{
   if(text==null||text.length()>4_000_000)throw new IllegalArgumentException();
   Object root=new Json(text).read();if(!(root instanceof Map<?,?> m))throw new IllegalArgumentException();
   if("NoRoute".equals(m.get("code")))return new Result(Status.NO_ROUTE,List.of(),"Sem rota retornada; não comprova ausência de pedágio");
   if(!"Ok".equals(m.get("code"))||!(m.get("routes") instanceof List<?> rs)||rs.isEmpty()||rs.size()>10)throw new IllegalArgumentException();
   List<List<RouteRoadHints.Step>> hints;
   try{hints=RouteRoadHints.parse(text);}catch(RuntimeException ignored){hints=List.of();}
   var out=new ArrayList<OpenRouting.Geometry>();long points=0;int routeIndex=0;
   for(var r:rs){
    if(!(r instanceof Map<?,?> route)||!(route.get("geometry") instanceof String line)||!(route.get("distance") instanceof Number distance)||!(route.get("duration") instanceof Number duration))throw new IllegalArgumentException();
    var steps=routeIndex<hints.size()?hints.get(routeIndex):List.<RouteRoadHints.Step>of();
    var geometry=new OpenRouting.Geometry(OpenRouting.decode(line),distance.doubleValue(),duration.doubleValue(),steps);
    points+=geometry.points().size();if(points>200000)throw new IllegalArgumentException();
    if(offset(origin,geometry.points().get(0))>1000||offset(destination,geometry.points().get(geometry.points().size()-1))>1000)throw new IllegalArgumentException();
    out.add(geometry);routeIndex++;
   }
   return new Result(Status.CANDIDATES,out,"Geometria candidata; rodovia, UF, sentido, vigência e cobertura exigem validação");
  }catch(RuntimeException e){return new Result(Status.INVALID,List.of(),"Resposta inválida ou geometria incompatível");}
 }
 private static double offset(GeoRouteMatcher.Coordinate a,GeoRouteMatcher.Coordinate b){return Math.hypot(GeoRouteMatcher.x(a,b),GeoRouteMatcher.y(a,b));}
 /** Strict, bounded JSON subset with complete standard strings and numeric values. */
 static final class Json{
  final String s;int i,n;Json(String s){this.s=s;}
  void ws(){while(i<s.length()&&" \t\r\n".indexOf(s.charAt(i))>=0)i++;}
  char peek(){ws();if(i>=s.length())throw new IllegalArgumentException();return s.charAt(i);}
  boolean take(char c){ws();if(i<s.length()&&s.charAt(i)==c){i++;return true;}return false;}
  void need(char c){if(!take(c))throw new IllegalArgumentException();}
  Object read(){Object v=value(0);ws();if(i!=s.length())throw new IllegalArgumentException();return v;}
  Object value(int depth){if(depth>40||++n>300000)throw new IllegalArgumentException();char c=peek();
   if(c=='{'){i++;var m=new LinkedHashMap<String,Object>();if(take('}'))return m;do{if(peek()!='"')throw new IllegalArgumentException();String k=string();need(':');if(m.containsKey(k))throw new IllegalArgumentException();m.put(k,value(depth+1));}while(take(','));need('}');return m;}
   if(c=='['){i++;var a=new ArrayList<Object>();if(take(']'))return a;do{a.add(value(depth+1));}while(take(','));need(']');return a;}
   if(c=='"')return string();
   for(String literal:List.of("true","false","null"))if(s.startsWith(literal,i)){i+=literal.length();return literal.equals("null")?null:Boolean.valueOf(literal);}
   int start=i;while(i<s.length()&&"-+0123456789.eE".indexOf(s.charAt(i))>=0)i++;
   String num=s.substring(start,i);if(num.length()>80||!num.matches("-?(0|[1-9][0-9]*)(\\.[0-9]+)?([eE][+-]?[0-9]+)?"))throw new IllegalArgumentException();
   double d=Double.parseDouble(num);if(!Double.isFinite(d))throw new IllegalArgumentException();return d;
  }
  String string(){need('"');var b=new StringBuilder();while(i<s.length()){char c=s.charAt(i++);if(c=='"')return b.toString();if(c<32)throw new IllegalArgumentException();if(c=='\\'){if(i>=s.length())throw new IllegalArgumentException();c=s.charAt(i++);switch(c){case '"','\\','/'->b.append(c);case 'b'->b.append('\b');case 'f'->b.append('\f');case 'n'->b.append('\n');case 'r'->b.append('\r');case 't'->b.append('\t');case 'u'->{if(i+4>s.length())throw new IllegalArgumentException();b.append((char)Integer.parseInt(s.substring(i,i+4),16));i+=4;}default->throw new IllegalArgumentException();}}else b.append(c);}throw new IllegalArgumentException();}
 }
}
