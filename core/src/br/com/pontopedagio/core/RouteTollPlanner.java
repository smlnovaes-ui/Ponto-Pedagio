package br.com.pontopedagio.core;

import java.net.URI;
import java.time.LocalDate;
import java.util.*;
import java.util.regex.Pattern;

/** City or address routing and toll assessment for the interactive route screen. */
public final class RouteTollPlanner {
 private RouteTollPlanner(){}
 private static final Pattern CITY=Pattern.compile("^([\\p{L} .'-]{2,100}?)\\s*[/,-]\\s*([A-Za-z]{2})$");

 public static Optional<GeoRouteMatcher.Coordinate> resolve(String input,URI geocoder,RoutingClient.Transport transport){
  if(input==null||input.length()>1000)return Optional.empty();
  var coordinates=LocationInput.coordinates(input);if(coordinates.isPresent())return coordinates;
  var city=CITY.matcher(input.strip());
  AddressResolver.Result result;
  if(city.matches()){
   result=GeocodingClient.searchCity(geocoder,city.group(1).strip(),city.group(2).toUpperCase(Locale.ROOT),transport);
  }else{
   var query=RouteDiscovery.query(input);
   if(query.isEmpty())return Optional.empty();
   result=GeocodingClient.searchReference(geocoder,query.get(),transport);
  }
  return result.status()==AddressResolver.Status.UNIQUE?Optional.of(result.candidates().get(0).point()):Optional.empty();
 }
 public static RouteWorkflow.RoundTrip search(String origin,String destination,URI geocoder,URI router,RoutingClient.Transport transport){
  var a=resolve(origin,geocoder,transport);var b=resolve(destination,geocoder,transport);
  if(a.isEmpty()||b.isEmpty()){
   var pending=new RouteWorkflow.Outcome(0,RouteWorkflow.Status.ADDRESS_PENDING,List.of(),"Origem ou destino não localizado de forma única. Informe cidade/UF ou endereço completo.");
   return new RouteWorkflow.RoundTrip(pending,pending);
  }
  return new RouteWorkflow.RoundTrip(RouteWorkflow.researchPoints(0,a.get(),b.get(),router,null,transport),
   RouteWorkflow.researchPoints(0,b.get(),a.get(),router,null,transport));
 }

 public static String describe(OpenRouting.Geometry geometry,NationalTollCatalog.Catalog catalog,LocalDate day){
  var assessment=TollRouteSimulator.simulateAndAssess(geometry,catalog,day);
  var sim=assessment.simulation();
  var money=java.text.NumberFormat.getCurrencyInstance(new Locale("pt","BR"));
  var km=new java.text.DecimalFormat("0.###",java.text.DecimalFormatSymbols.getInstance(new Locale("pt","BR")));
  var out=new StringBuilder().append("Distância da rota: ").append(km.format(geometry.distanceMeters()/1000)).append(" km\nData: ").append(day).append("\n");
  out.append("\nPraças físicas\n");
  if(sim.physical().isEmpty())out.append("Nenhuma identificada. Confira a cobertura da rota.\n");
  for(var passage:sim.physical()){
   var t=passage.toll();var tariff=t.verifiedTariff(1,day);
   out.append("• ").append(t.name()).append(" — ").append(t.road()).append("/").append(t.uf()).append(" km ").append(km.format(t.kmMeters()/1000d))
    .append(" — ").append(t.carExempt()?"Isento para automóvel":tariff==null?"Tarifa não confirmada":money.format(tariff));
   if(tariff!=null)out.append(" (desde ").append(t.validFrom()).append(")");
   if(!TollRouteSimulator.hasLocalRoadEvidence(geometry,passage))out.append(" · passagem não confirmada, fora do subtotal");
   out.append(" · ").append(t.direction()).append("\n");
   if(!t.sourceUrl().isBlank())out.append("  Fonte: ").append(t.sourceUrl()).append("\n");
  }
  var unlocated=TollRouteSimulator.unlocatedOnRoads(geometry,catalog);
  var directionPending=TollRouteSimulator.pendingDirection(geometry,catalog,day);
  if(!directionPending.isEmpty()){
   out.append("\nSentido de cobrança pendente\n");
   for(var t:directionPending.stream().limit(30).toList())
    out.append("• ").append(t.name()).append(" — ").append(t.road()).append("/").append(t.uf())
     .append(" km ").append(km.format(t.kmMeters()/1000d)).append("\n");
  }
  var unlocatedPhysical=unlocated.stream().filter(t->!NationalCatalogQuality.freeFlow(t)).toList();
  if(!unlocatedPhysical.isEmpty()){
   out.append("\nCadastros nas mesmas rodovias sem localização confirmada\n");
   out.append("A passagem por estes pontos ainda precisa ser verificada.\n");
   for(var t:unlocatedPhysical.stream().limit(30).toList()){
    var tariff=t.verifiedTariff(1,day);
    out.append("• ").append(t.name()).append(" — ").append(t.road()).append("/").append(t.uf())
     .append(" km ").append(km.format(t.kmMeters()/1000d));
    if(NationalCatalogQuality.freeFlow(t))out.append(" · Free Flow");
    if(!t.direction().isBlank())out.append(" · ").append(t.direction());
    out.append(tariff==null?" · tarifa a confirmar":" · referência "+money.format(tariff)).append("\n");
    if(!t.sourceUrl().isBlank())out.append("  Fonte: ").append(t.sourceUrl()).append("\n");
   }
   if(unlocatedPhysical.size()>30)out.append("Mais ").append(unlocatedPhysical.size()-30).append(" registros no catálogo.\n");
  }
  out.append("\nFree Flow — possíveis passagens\n");
  if(sim.freeFlow().isEmpty())out.append("Nenhum identificado na geometria disponível.\n");
  for(var passage:sim.freeFlow()){
   var t=passage.toll();
   out.append("• ").append(t.name()).append(" — ").append(t.road()).append("/").append(t.uf()).append(" km ").append(km.format(t.kmMeters()/1000d));
   var tariff=t.verifiedTariff(1,day);
   out.append(tariff==null?" — valor a confirmar":" — referência "+money.format(tariff));
   out.append(" · cobrança depende da regra aplicável.\n");
   if(!t.sourceUrl().isBlank())out.append("  Fonte: ").append(t.sourceUrl()).append("\n");
  }
  var unlocatedFlow=unlocated.stream().filter(NationalCatalogQuality::freeFlow).toList();
  if(!unlocatedFlow.isEmpty())out.append("Referências Free Flow nas rodovias, com passagem a confirmar\n");
  for(var t:unlocatedFlow.stream().limit(30).toList()){
   var tariff=t.verifiedTariff(1,day);
   out.append("• ").append(t.name()).append(" — ").append(t.road()).append("/").append(t.uf())
    .append(" km ").append(km.format(t.kmMeters()/1000d)).append(" · ").append(t.direction())
    .append(tariff==null?" · tarifa a confirmar":" · referência "+money.format(tariff)).append("\n");
   if(!t.sourceUrl().isBlank())out.append("  Fonte: ").append(t.sourceUrl()).append("\n");
  }
  var uncertainFlow=TollRouteSimulator.uncertainFreeFlow(geometry,catalog,day);
  if(!uncertainFlow.isEmpty())out.append(uncertainFlow.size()).append(" referência(s) Free Flow com localização ou trecho pendente.\n");
  out.append("\nSubtotal físico com tarifa confirmada: ").append(money.format(sim.physicalTotal())).append("\n");
  if(assessment.readyForFixedTotal())out.append("Total calculado: ").append(money.format(sim.physicalTotal()));
  else {
   out.append("Total final pendente de confirmação.\n");
   for(String blocker:assessment.blockers())out.append("• ").append(blocker).append("\n");
  }
  out.append("\nA identificação depende da geometria e da cobertura do catálogo. Confira o percurso antes de usar o total.");
  return out.toString();
 }
}
