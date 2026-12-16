package br.com.pontopedagio.core;
import java.time.LocalDate;
import java.util.*;
/** Candidate-only bridge: route geometry -> federal plazas -> concession sources -> tariff tables.
 * Does not infer passage, direction, historical validity or approval. */
public final class RouteInvestigation {
 private RouteInvestigation(){}
 public record Leg(String label,List<RouteCorridor.Candidate> plazas){public Leg{plazas=List.copyOf(plazas);}}
 public record Result(List<Leg> legs,List<StatementInvestigation.Discovery> sources,List<TariffInvestigation.Finding> tariffs){public Result{legs=List.copyOf(legs);sources=List.copyOf(sources);tariffs=List.copyOf(tariffs);}}
 /** One route hypothesis discovered from an arbitrary origin/destination pair. */
 public record Option(int number,OpenRouting.Geometry geometry,Leg leg){
  public Option{if(number<1)throw new IllegalArgumentException("Alternativa inválida");Objects.requireNonNull(geometry);Objects.requireNonNull(leg);}
 }
 /** All route hypotheses; no destination or city is encoded in this API. */
 public record SearchResult(List<Option> outbound,List<Option> inbound,List<StatementInvestigation.Discovery> sources,List<TariffInvestigation.Finding> tariffs){
  public SearchResult{outbound=List.copyOf(outbound);inbound=List.copyOf(inbound);sources=List.copyOf(sources);tariffs=List.copyOf(tariffs);}
 }
 public static Result investigate(OpenRouting.Geometry outbound,OpenRouting.Geometry inbound,LocalDate day,NationalPlazaCatalog.Catalog catalog,StatementInvestigation.Provider provider,TariffInvestigation.Provider tariffs){
  Objects.requireNonNull(outbound);Objects.requireNonNull(day);
  var legs=new ArrayList<Leg>();legs.add(new Leg("Ida",RouteCorridor.discover(outbound,catalog,day,80)));
  if(inbound!=null)legs.add(new Leg("Retorno",RouteCorridor.discover(inbound,catalog,day,80)));
  var names=new LinkedHashSet<String>();for(var leg:legs)for(var p:leg.plazas())names.add(p.plaza().concession());
  var sources=StatementInvestigation.discoverConcessions(names,provider,null);
  return new Result(legs,sources,TariffInvestigation.investigate(new StatementInvestigation.Result(List.of(),sources),tariffs));
 }
 /**
  * Generic route research used by the agents: every returned route alternative
  * is scanned, independently of the city names or a hard-coded destination.
  */
 public static SearchResult investigate(RouteWorkflow.RoundTrip trip,long revision,LocalDate day,NationalPlazaCatalog.Catalog catalog,StatementInvestigation.Provider provider,TariffInvestigation.Provider tariffs){
  Objects.requireNonNull(trip);Objects.requireNonNull(day);Objects.requireNonNull(catalog);Objects.requireNonNull(provider);Objects.requireNonNull(tariffs);
  var outbound=options(trip.outbound(),revision,"Ida",day,catalog);
  var inbound=options(trip.inbound(),revision,"Retorno",day,catalog);
  var names=new LinkedHashSet<String>();for(var option:outbound)for(var c:option.leg().plazas())names.add(c.plaza().concession());for(var option:inbound)for(var c:option.leg().plazas())names.add(c.plaza().concession());
  var sources=StatementInvestigation.discoverConcessions(names,provider,null);
  var findings=TariffInvestigation.investigate(new StatementInvestigation.Result(List.of(),sources),tariffs);
  return new SearchResult(outbound,inbound,sources,findings);
 }
 private static List<Option> options(RouteWorkflow.Outcome outcome,long revision,String label,LocalDate day,NationalPlazaCatalog.Catalog catalog){
  if(outcome==null||outcome.revision()!=revision||outcome.status()!=RouteWorkflow.Status.ROUTE_CANDIDATES)return List.of();
  var out=new ArrayList<Option>();int n=0;for(var geometry:outcome.alternatives())out.add(new Option(++n,geometry,new Leg(label,RouteCorridor.discover(geometry,catalog,day,80))));return List.copyOf(out);
 }
}
