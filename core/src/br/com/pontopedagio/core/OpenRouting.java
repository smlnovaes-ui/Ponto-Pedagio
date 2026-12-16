package br.com.pontopedagio.core;
import java.net.URI;
import java.util.*;
/** OSRM wire contract. No public demo host is selected by default. Geometry alone is not road identity. */
public final class OpenRouting {
 private OpenRouting(){}
 public record Geometry(List<GeoRouteMatcher.Coordinate> points,double distanceMeters,double durationSeconds,List<RouteRoadHints.Step> steps){
  public Geometry(List<GeoRouteMatcher.Coordinate> points,double distanceMeters,double durationSeconds){this(points,distanceMeters,durationSeconds,List.of());}
  public Geometry{points=List.copyOf(points);steps=List.copyOf(steps);if(points.size()<2||points.size()>100000||!Double.isFinite(distanceMeters)||distanceMeters<=0||!Double.isFinite(durationSeconds)||durationSeconds<=0)throw new IllegalArgumentException("Rota inválida");}
  public List<String> roads(){var out=new LinkedHashSet<String>();for(var step:steps)out.addAll(step.roads());return List.copyOf(out);}
 }
 public static URI request(URI endpoint,GeoRouteMatcher.Coordinate origin,GeoRouteMatcher.Coordinate destination){
  if(endpoint==null||!"https".equals(endpoint.getScheme())||endpoint.getHost()==null||endpoint.getUserInfo()!=null||endpoint.getQuery()!=null||endpoint.getFragment()!=null)throw new IllegalArgumentException("Servidor HTTPS autorizado necessário");
  return URI.create(endpoint.toString().replaceAll("/+$","")+"/route/v1/driving/"+origin.lon()+","+origin.lat()+";"+destination.lon()+","+destination.lat()+"?alternatives=true&steps=true&geometries=polyline6&overview=full");
 }
 /** OSRM encoded polyline6. Reject malformed, oversized or outside-world points. */
 public static List<GeoRouteMatcher.Coordinate> decode(String encoded){
  if(encoded==null||encoded.length()>2_000_000)throw new IllegalArgumentException("Geometria extensa");
  int[] pos={0};long lat=0,lon=0;var out=new ArrayList<GeoRouteMatcher.Coordinate>();
  while(pos[0]<encoded.length()){
   lat=Math.addExact(lat,value(encoded,pos));lon=Math.addExact(lon,value(encoded,pos));
   if(out.size()>=100000)throw new IllegalArgumentException("Geometria extensa");
   out.add(new GeoRouteMatcher.Coordinate(lat/1_000_000.0,lon/1_000_000.0));
  }
  if(out.size()<2)throw new IllegalArgumentException("Geometria incompleta");return List.copyOf(out);
 }
 private static long value(String s,int[] pos){
  long value=0;int shift=0;
  while(pos[0]<s.length()&&shift<=35){int c=s.charAt(pos[0]++)-63;if(c<0||c>63)throw new IllegalArgumentException("Polyline inválida");value|=(long)(c&31)<<shift;if((c&32)==0)return (value&1)==0?value>>>1:~(value>>>1);shift+=5;}
  throw new IllegalArgumentException("Polyline truncada");
 }
}
