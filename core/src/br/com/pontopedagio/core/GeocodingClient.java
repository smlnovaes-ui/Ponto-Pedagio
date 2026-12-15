package br.com.pontopedagio.core;
import java.net.*;import java.io.*;import java.util.*;import java.nio.charset.StandardCharsets;
/** Nominatim-compatible structured search, only via an explicitly authorized service. */
public final class GeocodingClient{
 private GeocodingClient(){}
 public record Query(String street,String city,String uf){public Query{if(street==null||city==null||uf==null||street.isBlank()||city.isBlank()||!uf.matches("[A-Z]{2}")||street.length()>200||city.length()>100)throw new IllegalArgumentException("Endereço insuficiente");}}
 private static String enc(String s){return URLEncoder.encode(s,StandardCharsets.UTF_8);}
 private static void validateEndpoint(URI endpoint){
  if(endpoint==null||!"https".equals(endpoint.getScheme())||endpoint.getHost()==null||endpoint.getUserInfo()!=null||endpoint.getQuery()!=null||endpoint.getFragment()!=null)throw new IllegalArgumentException("Geocodificador autorizado necessário");
 }
 public static URI request(URI endpoint,Query q){
  validateEndpoint(endpoint);
  return URI.create(endpoint.toString().replaceAll("/+$","")+"/search?format=jsonv2&addressdetails=1&countrycodes=br&limit=5&street="+enc(q.street())+"&city="+enc(q.city())+"&state="+enc(q.uf()));
 }
 /**
  * Bounded progressive search used by the address fields. It is deliberately
  * separate from {@link #search}: these are display candidates, not a route
  * authorization and not proof of an exact house number.
  */
 public static URI suggestionRequest(URI endpoint,String text){
  validateEndpoint(endpoint);
  if(text==null||text.strip().length()<3||text.length()>200)throw new IllegalArgumentException("Texto insuficiente");
  return URI.create(endpoint.toString().replaceAll("/+$","")+"/search?format=jsonv2&addressdetails=1&countrycodes=br&limit=8&accept-language=pt-BR&q="+enc(text.strip()+", Brasil"));
 }
 public static List<AddressSuggestion> suggest(URI endpoint,String text,RoutingClient.Transport transport){
  try{var uri=suggestionRequest(endpoint,text);return parseSuggestions(uri,transport.get(uri));}
  catch(IOException|RuntimeException e){return List.of();}
 }
 static List<AddressSuggestion> parseSuggestions(URI source,String json){
  if(json==null||json.length()>1000000)throw new IllegalArgumentException("Resposta extensa");
  if(!(new RoutingClient.Json(json).read() instanceof List<?> records)||records.size()>8)throw new IllegalArgumentException("Resposta inválida");
  var out=new ArrayList<AddressSuggestion>();var keys=new HashSet<String>();
  for(var row:records){
   if(!(row instanceof Map<?,?> r)||!(r.get("address") instanceof Map<?,?> a))continue;
   if(!"br".equals(a.get("country_code")))continue;
   String iso=string(a,"ISO3166-2-lvl4");if(!iso.matches("BR-[A-Z]{2}"))continue;
   String uf=iso.substring(3);
   String city=first(a,"city","town","municipality","village","county");if(city.isBlank())continue;
   String street=string(a,"road"),number=string(a,"house_number");
   String neighbourhood=first(a,"neighbourhood","suburb","quarter","city_district");
   String lat=string(r,"lat"),lon=string(r,"lon");
   try{
    var point=new GeoRouteMatcher.Coordinate(Double.parseDouble(lat),Double.parseDouble(lon));
    var precision=!street.isBlank()&&!number.isBlank()?AddressSuggestion.Precision.ADDRESS:!street.isBlank()?AddressSuggestion.Precision.STREET:!neighbourhood.isBlank()?AddressSuggestion.Precision.NEIGHBOURHOOD:AddressSuggestion.Precision.CITY;
    var suggestion=new AddressSuggestion(street,number,neighbourhood,city,uf,point,precision,source.getScheme()+"://"+source.getHost());
    if(keys.add(suggestion.key()))out.add(suggestion);
   }catch(RuntimeException ignored){}
  }
  return List.copyOf(out);
 }
 public static AddressResolver.Result search(URI endpoint,Query q,RoutingClient.Transport transport){
  try{return parse(q,request(endpoint,q),transport.get(request(endpoint,q)));}catch(IOException|RuntimeException e){return new AddressResolver.Result(AddressResolver.Status.NOT_FOUND,List.of());}
 }
 public static AddressResolver.Result searchReference(URI endpoint,Query q,RoutingClient.Transport transport){
  var exact=search(endpoint,q,transport);if(exact.status()!=AddressResolver.Status.NOT_FOUND)return exact;
  String road=q.street().replaceFirst("\\s+[0-9]+[A-Za-z]?$","").strip();
  if(road.isBlank())return exact;
  try{var street=new Query(road,q.city(),q.uf());var uri=request(endpoint,street);return parse(street,uri,transport.get(uri),true);}catch(IOException|RuntimeException e){return exact;}
 }
 static AddressResolver.Result parse(Query q,URI source,String json){return parse(q,source,json,false);}
 static AddressResolver.Result parse(Query q,URI source,String json,boolean reference){
  if(json==null||json.length()>1000000)throw new IllegalArgumentException("Resposta extensa");
  if(!(new RoutingClient.Json(json).read() instanceof List<?> records)||records.size()>5)throw new IllegalArgumentException("Resposta inválida");
  var matches=new ArrayList<AddressResolver.Entry>();
  for(var row:records){if(!(row instanceof Map<?,?> r)||!(r.get("address") instanceof Map<?,?> a))continue;
   if(!"br".equals(a.get("country_code"))||! ("BR-"+q.uf()).equals(a.get("ISO3166-2-lvl4")))continue;
   String city=string(a,"city");if(city.isBlank())city=string(a,"town");if(city.isBlank())city=string(a,"municipality");
   String street=string(a,"road"),number=string(a,"house_number");if(street.isBlank()||(!reference&&number.isBlank()))continue;
   if(!StatementGeography.normalize(q.street()).equals(StatementGeography.normalize(reference?street:street+" "+number))||!GeographicKnowledge.compatible(q.city(),city,q.uf()))continue;
   try{var point=new GeoRouteMatcher.Coordinate(Double.parseDouble(string(r,"lat")),Double.parseDouble(string(r,"lon")));if(point.lat()< -34||point.lat()>6||point.lon()< -74||point.lon()>-28)continue;matches.add(new AddressResolver.Entry(q.street(),city,q.uf(),point,source.getScheme()+"://"+source.getHost()));}catch(RuntimeException ignored){}
  }
  return AddressResolver.resolve(q.street(),q.city(),q.uf(),matches);
 }
 private static String string(Map<?,?> m,String key){return m.get(key) instanceof String s?s:"";}
 private static String first(Map<?,?> m,String... keys){for(String key:keys){String value=string(m,key);if(!value.isBlank())return value;}return "";}
}
