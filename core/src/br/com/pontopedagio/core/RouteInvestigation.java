package br.com.pontopedagio.core;
import java.time.LocalDate;
import java.util.*;
/** Candidate-only bridge: route geometry -> federal plazas -> concession sources -> tariff tables.
 * Does not infer passage, direction, historical validity or approval. */
public final class RouteInvestigation {
 private RouteInvestigation(){}
 public record Leg(String label,List<RouteCorridor.Candidate> plazas){public Leg{plazas=List.copyOf(plazas);}}
 public record Result(List<Leg> legs,List<StatementInvestigation.Discovery> sources,List<TariffInvestigation.Finding> tariffs){public Result{legs=List.copyOf(legs);sources=List.copyOf(sources);tariffs=List.copyOf(tariffs);}}
 public static Result investigate(OpenRouting.Geometry outbound,OpenRouting.Geometry inbound,LocalDate day,NationalPlazaCatalog.Catalog catalog,StatementInvestigation.Provider provider,TariffInvestigation.Provider tariffs){
  Objects.requireNonNull(outbound);Objects.requireNonNull(day);
  var legs=new ArrayList<Leg>();legs.add(new Leg("Ida",RouteCorridor.discover(outbound,catalog,day,80)));
  if(inbound!=null)legs.add(new Leg("Retorno",RouteCorridor.discover(inbound,catalog,day,80)));
  var names=new LinkedHashSet<String>();for(var leg:legs)for(var p:leg.plazas())names.add(p.plaza().concession());
  var sources=StatementInvestigation.discoverConcessions(names,provider,null);
  return new Result(legs,sources,TariffInvestigation.investigate(new StatementInvestigation.Result(List.of(),sources),tariffs));
 }
}
