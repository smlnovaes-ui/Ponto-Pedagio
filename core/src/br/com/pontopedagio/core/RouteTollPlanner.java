package br.com.pontopedagio.core;

import java.net.URI;
import java.time.*;
import java.util.*;
import java.util.regex.Pattern;

/** City or address routing and toll assessment for the interactive route screen. */
public final class RouteTollPlanner {
 private RouteTollPlanner(){}
 public record MapPoint(String label,String latitude,String longitude) {
  public String url(){return mapLink(latitude,longitude);}
 }
 /** Map references for the selected leg. Section accesses are explicitly approximate. */
 public static List<MapPoint> mapPoints(OpenRouting.Geometry geometry,NationalTollCatalog.Catalog catalog,LocalDate day){
  var sim=TollRouteSimulator.simulate(geometry,catalog,day);
  var passages=new ArrayList<TollRouteSimulator.Passage>();passages.addAll(sim.physical());passages.addAll(sim.freeFlow());
  passages.sort(Comparator.comparingDouble(TollRouteSimulator.Passage::distanceAlong));
  var points=new ArrayList<MapPoint>();
  for(var p:passages){var t=p.toll();if(!TollRouteSimulator.hasLocalRoadEvidence(geometry,p)||t.latitude().isBlank()||t.longitude().isBlank())continue;
   points.add(new MapPoint(t.name()+" · "+t.road()+(NationalCatalogQuality.freeFlow(t)?" · Free Flow":""),t.latitude(),t.longitude()));}
  for(var e:RodoanelSpmarSections.estimate(geometry,day))points.add(new MapPoint("Rodoanel "+e.section()+" · "+e.direction()+" · acesso aproximado",
   Double.toString(e.access().lat()),Double.toString(e.access().lon())));
  return List.copyOf(points);
 }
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

 public static String describeRoundTrip(String origin,String destination,OpenRouting.Geometry ida,OpenRouting.Geometry volta,
  NationalTollCatalog.Catalog catalog,LocalDate day){
  return describeRoundTrip(origin,destination,ida,volta,catalog,day,null);
 }
 public static String describeRoundTrip(String origin,String destination,OpenRouting.Geometry ida,OpenRouting.Geometry volta,
  NationalTollCatalog.Catalog catalog,LocalDate day,OfficialArtespLocations artesp){
  return describeRoundTrip(origin,destination,ida,volta,catalog,day,artesp,FlowRouteOptions.empty(),FlowRouteOptions.empty());
 }
 public static String describeRoundTrip(String origin,String destination,OpenRouting.Geometry ida,OpenRouting.Geometry volta,
  NationalTollCatalog.Catalog catalog,LocalDate day,OfficialArtespLocations artesp,FlowRouteOptions outbound,FlowRouteOptions inbound){
  return describeRoundTrip(origin,destination,ida,volta,catalog,catalog,day,artesp,outbound,inbound);
 }
 /** Each leg can use its own validated research overlay. */
 public static String describeRoundTrip(String origin,String destination,OpenRouting.Geometry ida,OpenRouting.Geometry volta,
  NationalTollCatalog.Catalog idaCatalog,NationalTollCatalog.Catalog voltaCatalog,LocalDate day,
  OfficialArtespLocations artesp,FlowRouteOptions outbound,FlowRouteOptions inbound){
  return describeRoundTrip(origin,destination,ida,volta,idaCatalog,voltaCatalog,day,artesp,outbound,inbound,List.of(),List.of());
 }
 public static String describeRoundTrip(String origin,String destination,OpenRouting.Geometry ida,OpenRouting.Geometry volta,
  NationalTollCatalog.Catalog idaCatalog,NationalTollCatalog.Catalog voltaCatalog,LocalDate day,
  OfficialArtespLocations artesp,FlowRouteOptions outbound,FlowRouteOptions inbound,List<String> idaPending,List<String> voltaPending){
  LocalDate idaDay=outbound.departure()==null?day:outbound.departure().toLocalDate();
  LocalDate voltaDay=inbound.departure()==null?day:inbound.departure().toLocalDate();
  var a=assessment(ida,idaCatalog,idaDay,outbound,idaPending);
  var b=assessment(volta,voltaCatalog,voltaDay,inbound,voltaPending);
  var money=java.text.NumberFormat.getCurrencyInstance(new Locale("pt","BR"));
  var sum=a.simulation().confirmedTotal().add(b.simulation().confirmedTotal());
  String total=a.readyForFixedTotal()&&b.readyForFixedTotal()
   ?"Total calculado ida e volta: "+money.format(sum)
   :"Subtotal confirmado ida e volta: "+money.format(sum)+" · total pendente de conferência";
  return "IDA · "+origin+" → "+destination+"\n"+describe(ida,idaCatalog,idaDay,artesp,outbound,idaPending)+
   "\n\nVOLTA · "+destination+" → "+origin+"\n"+describe(volta,voltaCatalog,voltaDay,artesp,inbound,voltaPending)+"\n\n"+total;
 }

 public static String describe(OpenRouting.Geometry geometry,NationalTollCatalog.Catalog catalog,LocalDate day){
  return describe(geometry,catalog,day,null);
 }
 private static TollRouteSimulator.Assessment assessment(OpenRouting.Geometry geometry,NationalTollCatalog.Catalog catalog,
  LocalDate day,FlowRouteOptions options){
  var sim=TollRouteSimulator.simulate(geometry,catalog,day,150,options.departure(),options.traversals());
  return TollRouteSimulator.assess(geometry,sim,catalog,day);
 }
 private static TollRouteSimulator.Assessment assessment(OpenRouting.Geometry geometry,NationalTollCatalog.Catalog catalog,
  LocalDate day,FlowRouteOptions options,List<String> pending){
  var a=assessment(geometry,catalog,day,options);
  if(pending.isEmpty())return a;
  var blockers=new ArrayList<>(a.blockers());blockers.addAll(pending);
  return new TollRouteSimulator.Assessment(a.simulation(),false,blockers);
 }
 private static String describe(OpenRouting.Geometry geometry,NationalTollCatalog.Catalog catalog,LocalDate day,OfficialArtespLocations artesp){
  return describe(geometry,catalog,day,artesp,FlowRouteOptions.empty(),List.of());
 }
 private static String describe(OpenRouting.Geometry geometry,NationalTollCatalog.Catalog catalog,LocalDate day,
  OfficialArtespLocations artesp,FlowRouteOptions options,List<String> pending){
  var assessment=assessment(geometry,catalog,day,options,pending);
  var sim=assessment.simulation();
  var money=java.text.NumberFormat.getCurrencyInstance(new Locale("pt","BR"));
  var km=new java.text.DecimalFormat("0.###",java.text.DecimalFormatSymbols.getInstance(new Locale("pt","BR")));
  var out=new StringBuilder().append("Distância da rota: ").append(km.format(geometry.distanceMeters()/1000)).append(" km\nData: ").append(day).append("\n");
  out.append("\nPraças físicas\n");
  if(sim.physical().isEmpty())out.append("Nenhuma identificada. Confira a cobertura da rota.\n");
  for(var passage:sim.physical()){
   var t=passage.toll().at(day);var tariff=t.verifiedTariff(1,day);
   out.append("• ").append(t.name()).append(" — ").append(t.road()).append("/").append(t.uf()).append(" km ").append(km.format(t.kmMeters()/1000d))
    .append(" — ").append(t.carExempt()?"Isento para automóvel":tariff==null?"Tarifa não confirmada":money.format(tariff));
   if(tariff!=null)out.append(" (desde ").append(t.validFrom()).append(")");
   if(!TollRouteSimulator.hasLocalRoadEvidence(geometry,passage))out.append(" · passagem não confirmada, fora do subtotal");
   out.append(" · ").append(t.direction()).append("\n");
   if(!t.sourceUrl().isBlank())out.append("  Fonte: ").append(t.sourceUrl()).append("\n");
   if(!t.latitude().isBlank()&&!t.longitude().isBlank())out.append("  Mapa: ").append(mapLink(t.latitude(),t.longitude())).append("\n");
   if(OfficialRioSpLocations.hasLocation(t))out.append("  Localização ANTT: ").append(OfficialRioSpLocations.SOURCE).append("\n");
   VerifiedTollLocations.find(t).ifPresent(e->out.append("  Localização aproximada: OpenStreetMap © colaboradores · ").append(e.mapUrl()).append("\n"));
   if(t.id().equals("state-vialagos-rj124-22"))out.append("  Localização oficial: ").append(OfficialStateTollLocations.VIA_LAGOS_LOCATION)
    .append(" · coordenadas aproximadas: ").append(OfficialStateTollLocations.VIA_LAGOS_MAP).append("\n");
   OfficialMinasTollLocations.find(t).ifPresent(e->out.append("  Localização oficial: ").append(e.source()).append("\n"));
   if(artesp!=null)artesp.find(t).ifPresent(e->out.append("  Referência geográfica ARTESP: ").append(e.url()).append("\n"));
   OfficialReviewedTariffs.find(t).filter(s->s.source().equals(OfficialReviewedTariffs.FLUMINENSE)||s.source().equals(OfficialReviewedTariffs.ECOPONTE))
    .ifPresent(s->out.append("  Localização oficial: ").append(s.source().equals(OfficialReviewedTariffs.FLUMINENSE)?
     OfficialReviewedTariffs.FLUMINENSE_LOCATION:OfficialReviewedTariffs.ECOPONTE_LOCATION).append("\n"));
   OfficialReviewedTariffs.find(t).filter(s->s.source().equals(OfficialReviewedTariffs.CRISTAIS)&&
    s.lat().equals(t.latitude())&&s.lon().equals(t.longitude())).ifPresent(s->
     out.append("  Localização ANTT: ").append(OfficialReviewedTariffs.CRISTAIS_LOCATION).append("\n"));
  }
  out.append(TollBenefitResearch.reviewedForRoute(sim,catalog));
  for(var note:sim.blockingReview().notes())out.append("\n").append(note).append("\n  Fonte: ").append(OfficialBlockingPlazas.SOURCE).append("\n");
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
  out.append("\nFree Flow — passagens na geometria\n");
  if(sim.freeFlow().isEmpty())out.append("Nenhum identificado na geometria disponível.\n");
  for(var passage:sim.freeFlow()){
   var t=passage.toll();
   out.append("• ").append(t.name()).append(" — ").append(t.road()).append("/").append(t.uf()).append(" km ").append(km.format(t.kmMeters()/1000d));
   if(OfficialDutraFreeFlow.covered(t,sim.sections())){
    out.append(" · incluído no trecho expressa confirmado.\n");continue;
   }
   var passageTime=PassageClock.estimate(geometry,passage,options.departure());
   var tariff=passageTime.isPresent()?FixedFreeFlowRules.chargeAt(geometry,passage,passageTime.get()):
    options.departure()!=null&&OfficialRioSantosFreeFlow.hasRule(t)?null:FixedFreeFlowRules.charge(geometry,passage,day);
   if(OfficialRioSantosFreeFlow.hasRule(t)&&tariff==null)
    out.append(" — R$ 4,90 ou R$ 8,10 conforme horário e feriado");
   else out.append(tariff==null?" — valor a confirmar":" — "+money.format(tariff));
   out.append(tariff==null?(OfficialRioSantosFreeFlow.hasRule(t)?" · horário da passagem a confirmar.\n":" · regra de cobrança pendente.\n"):" · cobrança por passagem.\n");
   if(passageTime.isPresent())out.append("  Horário estimado: ").append(passageTime.get()).append("\n");
   if(!t.sourceUrl().isBlank())out.append("  Fonte: ").append(t.sourceUrl()).append("\n");
   out.append("  Mapa: ").append(mapLink(t.latitude(),t.longitude())).append("\n");
   if(t.id().startsWith("ecovias-siga-facil-2026-"))out.append("  Mapa oficial de referência: ").append(OfficialAnchietaImigrantesCatalog.MAP_SOURCE).append("\n");
   if(!OfficialNova381Catalog.hasRule(t))Nova381Locations.find(t).ifPresent(e->{
    out.append("  Coordenadas do cadastro ANTT via Teraserv: ").append(e.page()).append("\n");
    if(e.kmConflict())out.append("  Quilometragem divergente com a concessionária.\n");
   });
   if(OfficialNova381Catalog.hasRule(t))out.append("  Regra por pórtico: ").append(OfficialNova381Catalog.RULE_SOURCE).append("\n");
  }
  if(!sim.sections().charges().isEmpty()){
   out.append("\nDutra · trechos expressos informados\n");
   for(var c:sim.sections().charges()){
    var t=c.traversal();
    out.append("• ").append(t.segment()).append(" · ").append(t.enteredAt()).append(" · ").append(t.dayType())
     .append(" · ").append(money.format(c.amount())).append(c.confirmed()?"\n":" (estimativa, fora do total)\n");
   }
   out.append("Fonte: ").append(OfficialDutraFreeFlow.SOURCE).append("\n");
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
  if(!uncertainFlow.isEmpty()){
   out.append("\nFree Flow com localização ou trecho a confirmar\n");
   for(var t:uncertainFlow.stream().limit(30).toList()){
    out.append("• ").append(t.name()).append(" — ").append(t.road()).append("/").append(t.uf())
     .append(" km ").append(km.format(t.kmMeters()/1000d));
    if(ChatGptTollLessons.blocksFixedCharge(t))out.append(" · cobrança por trecho, acessos a confirmar");
    ArtespFreeFlowTables.sectionReference(t,day).ifPresent(f->out.append("\n  Referência do trecho P2A: R$ ")
     .append(f.full().toPlainString().replace('.',',')).append(" · Deliberação ARTESP ").append(f.act())
     .append(" · ").append(f.source()));
    if(OfficialRioSantosFreeFlow.hasRule(t))out.append(" · R$ 4,90 ou R$ 8,10 conforme horário e feriado");
    out.append(" · fora do subtotal\n");
    if(!t.sourceUrl().isBlank())out.append("  Fonte: ").append(t.sourceUrl()).append("\n");
   }
  }
  out.append("\nSubtotal físico com tarifa confirmada: ").append(money.format(sim.physicalTotal())).append("\n");
  out.append("Subtotal Free Flow com tarifa por passagem confirmada: ").append(money.format(sim.fixedFreeFlowTotal())).append("\n");
  out.append("Subtotal confirmado: ").append(money.format(sim.confirmedTotal())).append("\n");
  var sections=RodoanelSpmarSections.estimate(geometry,day);
  if(!sections.isEmpty()){
   out.append("\nRodoanel SPMAR — estimativa por trecho\n");
   for(var e:sections)out.append("• ").append(e.section()).append(" · ").append(money.format(e.tariff()))
    .append(" · referência ").append(e.direction()).append(" (acesso aproximado, praça a confirmar)\n  Mapa: ")
    .append(mapLink(Double.toString(e.access().lat()),Double.toString(e.access().lon()))).append("\n");
   out.append("  Tabela de referência desde ").append(RodoanelSpmarSections.REFERENCE_EFFECTIVE_FROM).append(" · confira a vigência e as alças.\n");
   out.append("  Tarifas: ").append(RodoanelSpmarSections.TARIFF_SOURCE).append("\n");
   out.append("  Regra de saída: ").append(RodoanelSpmarSections.RULE_SOURCE).append("\n");
   out.append("Estimativa com Rodoanel: ").append(money.format(sim.confirmedTotal().add(sections.stream().map(RodoanelSpmarSections.Estimate::tariff).reduce(java.math.BigDecimal.ZERO,java.math.BigDecimal::add))))
    .append(" (sujeita à confirmação das alças).\n");
  }
  if(assessment.readyForFixedTotal())out.append("Total calculado: ").append(money.format(sim.confirmedTotal()));
  else {
   out.append("Total final pendente de confirmação.\n");
   for(String blocker:assessment.blockers())out.append("• ").append(blocker).append("\n");
  }
  out.append("\nA identificação depende da geometria e da cobertura do catálogo. Confira o percurso antes de usar o total.");
  return out.toString();
 }
 private static String mapLink(String latitude,String longitude){
  return "https://www.google.com/maps/search/?api=1&query="+latitude.replace(',','.')+","+longitude.replace(',','.');
 }
}
