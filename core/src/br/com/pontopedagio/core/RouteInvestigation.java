package br.com.pontopedagio.core;
import java.time.LocalDate;
import java.util.*;
/** Candidate-only bridge: route geometry -> federal plazas -> concession sources -> tariff tables.
 * Does not infer passage, direction, historical validity or approval. */
public final class RouteInvestigation {
 private RouteInvestigation(){}
 public record Leg(String label,List<RouteCorridor.Candidate> plazas){public Leg{plazas=List.copyOf(plazas);}}
 public record Result(List<Leg> legs,List<StatementInvestigation.Discovery> sources,List<TariffInvestigation.Finding> tariffs){public Result{legs=List.copyOf(legs);sources=List.copyOf(sources);tariffs=List.copyOf(tariffs);}}
 public record EngineResult(Result research,RouteTariffConference.Result conference){}
 /** Source discovery is scoped to the simulator's passages and unresolved leads. */
 public static EngineResult investigateEngine(OpenRouting.Geometry outbound,OpenRouting.Geometry inbound,
   LocalDate day,NationalTollCatalog.Catalog catalog,StatementInvestigation.Provider provider,
   TariffInvestigation.Provider tariffs){
  var conference=RouteTariffConference.inspect(outbound,inbound,catalog,day);
  var plazas=NationalTollCatalog.toPlazaCatalog(catalog);
  var legs=new ArrayList<Leg>();
  legs.add(new Leg("Ida",RouteCorridor.discover(outbound,plazas,day,80)));
  if(inbound!=null)legs.add(new Leg("Retorno",RouteCorridor.discover(inbound,plazas,day,80)));
  var names=new LinkedHashSet<String>();
  for(var leg:conference.legs())for(var row:leg.researchTasks())
   if(row.status()!=RouteTariffConference.Status.PENDING_PASSAGE&&!row.toll().concession().isBlank())
    names.add(row.toll().concession());
  var sources=StatementInvestigation.discoverConcessions(names,provider,null);
  return new EngineResult(new Result(legs,sources,TariffInvestigation.investigate(
    new StatementInvestigation.Result(List.of(),sources),tariffs)),conference);
 }
 public static Result investigate(OpenRouting.Geometry outbound,OpenRouting.Geometry inbound,LocalDate day,NationalPlazaCatalog.Catalog catalog,StatementInvestigation.Provider provider,TariffInvestigation.Provider tariffs){
  Objects.requireNonNull(outbound);Objects.requireNonNull(day);
  var legs=new ArrayList<Leg>();legs.add(new Leg("Ida",RouteCorridor.discover(outbound,catalog,day,80)));
  if(inbound!=null)legs.add(new Leg("Retorno",RouteCorridor.discover(inbound,catalog,day,80)));
  var names=new LinkedHashSet<String>();for(var leg:legs)for(var p:leg.plazas())names.add(p.plaza().concession());
  var sources=StatementInvestigation.discoverConcessions(names,provider,null);
  return new Result(legs,sources,TariffInvestigation.investigate(new StatementInvestigation.Result(List.of(),sources),tariffs));
 }
}
