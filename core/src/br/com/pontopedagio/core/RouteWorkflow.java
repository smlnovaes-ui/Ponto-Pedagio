package br.com.pontopedagio.core;
import java.net.URI;
import java.util.*;
/** NEXUS-facing advisory result scoped to the original revision. Never marks research complete. */
public final class RouteWorkflow{
 private RouteWorkflow(){}
 public enum Status { ADDRESS_PENDING, ROUTE_PENDING, ROUTE_CANDIDATES, OBSOLETE }
 public record Outcome(long revision,Status status,List<OpenRouting.Geometry> alternatives,String message){public Outcome{alternatives=List.copyOf(alternatives);}}
 public static Outcome research(long revision,AddressResolver.Result origin,AddressResolver.Result destination,URI endpoint,RoutingClient.Transport transport){
  return research(revision,origin,destination,endpoint,null,transport);
 }
 public static Outcome research(long revision,AddressResolver.Result origin,AddressResolver.Result destination,URI endpoint,URI fallback,RoutingClient.Transport transport){
  if(origin.status()!=AddressResolver.Status.UNIQUE||destination.status()!=AddressResolver.Status.UNIQUE)return new Outcome(revision,Status.ADDRESS_PENDING,List.of(),"Localização de origem ou destino pendente");
  return researchPoints(revision,origin.candidates().get(0).point(),destination.candidates().get(0).point(),endpoint,fallback,transport);
 }
 public static Outcome researchPoints(long revision,GeoRouteMatcher.Coordinate origin,GeoRouteMatcher.Coordinate destination,URI endpoint,URI fallback,RoutingClient.Transport transport){
  if(endpoint==null)return new Outcome(revision,Status.ROUTE_PENDING,List.of(),"Servidor autorizado não configurado");
  var loop=SpecialistLoops.cartografo(endpoint,fallback,origin,destination,transport);
  var r=loop.value();if(r==null)return new Outcome(revision,Status.ROUTE_PENDING,List.of(),"Roteamento não validado: "+loop.state());
  return new Outcome(revision,r.status()==RoutingClient.Status.CANDIDATES?Status.ROUTE_CANDIDATES:Status.ROUTE_PENDING,r.routes(),r.reason());
 }
 public record RoundTrip(Outcome outbound,Outcome inbound){}
 public static RoundTrip searchTrip(long revision,GeocodingClient.Query origin,GeocodingClient.Query destination,URI geocoder,URI router,RoutingClient.Transport transport,boolean authorized,boolean returnsDriving){
  if(!authorized||geocoder==null||router==null){var p=new Outcome(revision,Status.ROUTE_PENDING,List.of(),"Serviços autorizados não configurados");return new RoundTrip(p,p);}
  var a=GeocodingClient.search(geocoder,origin,transport);var b=GeocodingClient.search(geocoder,destination,transport);
  var ida=research(revision,a,b,router,transport);
  return new RoundTrip(ida,returnsDriving?research(revision,b,a,router,transport):new Outcome(revision,Status.ROUTE_PENDING,List.of(),"Retorno dirigindo não confirmado"));
 }
 public static RoundTrip searchLocalFirst(long revision,GeocodingClient.Query origin,GeocodingClient.Query destination,LocalAddressIndex.Index index,URI geocoder,URI router,RoutingClient.Transport transport,boolean authorized,boolean returnsDriving){
  if(!authorized||router==null){var p=new Outcome(revision,Status.ROUTE_PENDING,List.of(),"Roteador autorizado necessário");return new RoundTrip(p,p);}
  var a=LocalAddressIndex.resolve(index,origin);var b=LocalAddressIndex.resolve(index,destination);
  if(geocoder!=null&&a.status()==AddressResolver.Status.NOT_FOUND)a=GeocodingClient.search(geocoder,origin,transport);
  if(geocoder!=null&&b.status()==AddressResolver.Status.NOT_FOUND)b=GeocodingClient.search(geocoder,destination,transport);
  var ida=research(revision,a,b,router,transport);
  return new RoundTrip(ida,returnsDriving?research(revision,b,a,router,transport):new Outcome(revision,Status.ROUTE_PENDING,List.of(),"Retorno não confirmado"));
 }
 public record Corridor(int alternative,List<RouteCorridor.Candidate> plazas){public Corridor{plazas=List.copyOf(plazas);}}
 public static List<Corridor> corridors(Outcome outcome,long revision,NationalPlazaCatalog.Catalog catalog,java.time.LocalDate day){
  if(outcome.revision()!=revision||outcome.status()!=Status.ROUTE_CANDIDATES)return List.of();
  var result=new ArrayList<Corridor>();int n=0;
  for(var geometry:outcome.alternatives())result.add(new Corridor(++n,RouteCorridor.discover(geometry,catalog,day,80)));
  return List.copyOf(result);
 }
 public static Outcome current(Outcome outcome,long revision){return outcome.revision()==revision?outcome:new Outcome(revision,Status.OBSOLETE,List.of(),"Atendimento alterado; refazer pesquisa");}
}
