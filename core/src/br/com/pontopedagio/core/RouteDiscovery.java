package br.com.pontopedagio.core;
import java.net.URI;
import java.util.*;
import java.util.regex.*;
/** Converts an action address into a bounded geocoder query. Never substitutes a city centre. */
public final class RouteDiscovery {
 private RouteDiscovery(){}
 private static final Pattern END=Pattern.compile("(?iu)([\\p{L}][\\p{L} .'-]*?)\\s*[-/, ]\\s*(AC|AL|AP|AM|BA|CE|DF|ES|GO|MA|MT|MS|MG|PA|PB|PR|PE|PI|RJ|RN|RS|RO|RR|SC|SP|SE|TO)(?=\\b)");
 private static final Pattern STREET=Pattern.compile("(?iu)^(.+?)[, ]+([0-9]+[A-Z]?(?:\\s*[-–]\\s*[0-9]+)?)(?=\\s|,|$)");
 public static Optional<GeocodingClient.Query> query(String raw){
  if(raw==null||raw.length()>1000)return Optional.empty();
  String clean=raw.replace("*","").replaceAll("[()]", " ").strip();
  Matcher m=END.matcher(clean);String city=null,uf=null;int cityStart=-1;
  while(m.find()){city=m.group(1).strip().replaceFirst("(?iu)^Centro\\s+", "");uf=m.group(2).toUpperCase(Locale.ROOT);cityStart=m.start();}
  if(city==null)return Optional.empty();
  String before=clean.substring(0,cityStart).strip();Matcher s=STREET.matcher(before);
  if(!s.find()){String streetOnly=before.replaceAll("[, -]+$","").strip();if(!streetOnly.matches("(?iu)^(Rua|R\\.|Avenida|Av\\.?|Travessa|Alameda|Estrada)\\s+.+"))return Optional.empty();try{return Optional.of(new GeocodingClient.Query(streetOnly,city,uf));}catch(IllegalArgumentException e){return Optional.empty();}}
  String street=s.group(1).strip().replaceFirst("(?iu)^R\\.\\s+","Rua ").replaceFirst("(?iu)^Av\\.?\\s+","Avenida ");
  String number=s.group(2);
  // Midpoint is a routing reference, not a confirmed house number.
  if(number.matches("[0-9]+\\s*[-–]\\s*[0-9]+")){try{String[] bounds=number.split("\\s*[-–]\\s*");number=Long.toString((Long.parseLong(bounds[0])+Long.parseLong(bounds[1]))/2);}catch(RuntimeException e){return Optional.empty();}}
  try{return Optional.of(new GeocodingClient.Query(street+" "+number,city,uf));}catch(IllegalArgumentException e){return Optional.empty();}
 }
 public record Providers(URI geocoder,URI router,boolean authorized){}
 public static RouteWorkflow.RoundTrip search(Intake intake,Intake.RouteRequest request,Providers providers,RoutingClient.Transport transport){
  return searchLocations(request.revision(),intake.value(Nexus.Field.ORIGIN),intake.value(Nexus.Field.DESTINATION),providers,transport,intake.value(Nexus.Field.RETURN).equals("Dirigindo"));
 }
 public static RouteWorkflow.RoundTrip searchLocations(long revision,String origin,String destination,Providers providers,RoutingClient.Transport transport,boolean returnsDriving){
  if(!providers.authorized()||providers.router()==null){var p=new RouteWorkflow.Outcome(revision,RouteWorkflow.Status.ROUTE_PENDING,List.of(),"Roteador autorizado necessário");return new RouteWorkflow.RoundTrip(p,p);}
  var a=resolve(origin,providers,transport);var b=resolve(destination,providers,transport);
  if(a.isEmpty()||b.isEmpty()){var pending=new RouteWorkflow.Outcome(revision,RouteWorkflow.Status.ADDRESS_PENDING,List.of(),"Localização pendente; confirme somente a referência necessária.");return new RouteWorkflow.RoundTrip(pending,pending);}
  var ida=RouteWorkflow.researchPoints(revision,a.get(),b.get(),providers.router(),null,transport);
  var volta=returnsDriving?RouteWorkflow.researchPoints(revision,b.get(),a.get(),providers.router(),null,transport):new RouteWorkflow.Outcome(revision,RouteWorkflow.Status.ROUTE_PENDING,List.of(),"Retorno não confirmado");
  return new RouteWorkflow.RoundTrip(ida,volta);
 }
 private static Optional<GeoRouteMatcher.Coordinate> resolve(String raw,Providers providers,RoutingClient.Transport transport){
  var direct=LocationInput.coordinates(raw);if(direct.isPresent())return direct;
  var q=query(raw);if(q.isEmpty()||providers.geocoder()==null)return Optional.empty();
  var r=GeocodingClient.searchReference(providers.geocoder(),q.get(),transport);
  return r.status()==AddressResolver.Status.UNIQUE?Optional.of(r.candidates().get(0).point()):Optional.empty();
 }
 public static RouteWorkflow.RoundTrip search(Intake.RouteRequest request,GeocodingClient.Query a,GeocodingClient.Query b,Providers providers,RoutingClient.Transport transport,boolean returnsDriving){
  return RouteWorkflow.searchTrip(request.revision(),a,b,providers.geocoder(),providers.router(),transport,providers.authorized(),returnsDriving);
 }
}
