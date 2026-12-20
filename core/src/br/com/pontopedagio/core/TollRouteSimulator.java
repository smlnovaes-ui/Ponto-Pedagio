package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

/**
 * Simulates a route strictly from a Ponto Rota catalog already held locally.
 * Free Flow candidates remain separate because a fixed charge needs its entry/exit rule.
 */
public final class TollRouteSimulator {
 private TollRouteSimulator(){}
 private static final double MAX_CONFIRMED_OFFSET_METERS=150d;

 public record Passage(NationalTollCatalog.Toll toll,double distanceAlong,double offset){
  public Passage{Objects.requireNonNull(toll);if(!Double.isFinite(distanceAlong)||!Double.isFinite(offset)||distanceAlong<0||offset<0)throw new IllegalArgumentException("passagem inválida");}
 }
 public record Simulation(List<Passage> physical,List<Passage> freeFlow,BigDecimal physicalTotal,int physicalWithoutCarTariff,
  BigDecimal fixedFreeFlowTotal,int freeFlowWithoutFixedRule,OfficialDutraFreeFlow.Result sections,OfficialBlockingPlazas.Review blockingReview){
  public Simulation(List<Passage> physical,List<Passage> freeFlow,BigDecimal physicalTotal,int physicalWithoutCarTariff,
   BigDecimal fixedFreeFlowTotal,int freeFlowWithoutFixedRule,OfficialDutraFreeFlow.Result sections){
   this(physical,freeFlow,physicalTotal,physicalWithoutCarTariff,fixedFreeFlowTotal,freeFlowWithoutFixedRule,sections,OfficialBlockingPlazas.Review.empty());
  }
  public Simulation(List<Passage> physical,List<Passage> freeFlow,BigDecimal physicalTotal,int physicalWithoutCarTariff,
   BigDecimal fixedFreeFlowTotal,int freeFlowWithoutFixedRule){
   this(physical,freeFlow,physicalTotal,physicalWithoutCarTariff,fixedFreeFlowTotal,freeFlowWithoutFixedRule,
    new OfficialDutraFreeFlow.Result(List.of(),List.of()));
  }
  public Simulation(List<Passage> physical,List<Passage> freeFlow,BigDecimal physicalTotal,int physicalWithoutCarTariff){
   this(physical,freeFlow,physicalTotal,physicalWithoutCarTariff,BigDecimal.ZERO,freeFlow.size());
  }
  public Simulation{
   physical=List.copyOf(physical);freeFlow=List.copyOf(freeFlow);Objects.requireNonNull(physicalTotal);Objects.requireNonNull(fixedFreeFlowTotal);Objects.requireNonNull(sections);Objects.requireNonNull(blockingReview);
   if(physicalWithoutCarTariff<0||freeFlowWithoutFixedRule<0||freeFlowWithoutFixedRule>freeFlow.size())throw new IllegalArgumentException("tarifas ausentes inválidas");
  }
  public BigDecimal confirmedTotal(){return physicalTotal.add(fixedFreeFlowTotal);}
 }
 /** A fixed total can feed a PDF only when no locally detected ambiguity remains. */
 public record Assessment(Simulation simulation,boolean readyForFixedTotal,List<String> blockers){
  public Assessment{
   Objects.requireNonNull(simulation);blockers=List.copyOf(blockers==null?List.of():blockers);
   if(readyForFixedTotal!=blockers.isEmpty())throw new IllegalArgumentException("situação de fechamento inválida");
  }
 }

 public static Simulation simulate(OpenRouting.Geometry geometry,NationalTollCatalog.Catalog catalog,LocalDate day){
  return simulate(geometry,catalog,day,150d);
 }
 public static Simulation simulate(OpenRouting.Geometry geometry,NationalTollCatalog.Catalog catalog,LocalDate day,double baseTolerance){
  return simulate(geometry,catalog,day,baseTolerance,null,List.of());
 }
 public static Simulation simulate(OpenRouting.Geometry geometry,NationalTollCatalog.Catalog catalog,LocalDate day,
  double baseTolerance,LocalDateTime departure,List<OfficialDutraFreeFlow.Traversal> traversals){
  Objects.requireNonNull(geometry);Objects.requireNonNull(catalog);Objects.requireNonNull(day);
  var sections=OfficialDutraFreeFlow.calculate(geometry,traversals,departure);
  var byPlaza=new HashMap<String,NationalTollCatalog.Toll>();
  for(var toll:catalog.tolls())byPlaza.putIfAbsent(key(toll.name(),toll.road(),toll.uf(),toll.kmMeters()),toll);

  var physical=new ArrayList<Passage>();var freeFlow=new ArrayList<Passage>();var seen=new HashSet<String>();
  BigDecimal total=BigDecimal.ZERO;int missing=0;
  var plazas=NationalTollCatalog.toPlazaCatalog(catalog);
  var physicalCatalog=new NationalPlazaCatalog.Catalog(plazas.plazas().stream()
   .filter(p->{var t=byPlaza.get(key(p.name(),p.road(),p.uf(),p.kmMeters()));return t!=null&&!NationalCatalogQuality.freeFlow(t);}).toList(),
   plazas.rejected(),plazas.retrievedAt());
  for(var candidate:RouteCorridor.discoverPhysical(geometry,physicalCatalog,day,baseTolerance)){
   var plaza=candidate.plaza();var toll=byPlaza.get(key(plaza.name(),plaza.road(),plaza.uf(),plaza.kmMeters()));
   if(toll==null||NationalCatalogQuality.nonCharge(toll)||!seen.add(toll.id()))continue;
   var passage=new Passage(toll,candidate.distanceAlong(),candidate.offset());
   if(NationalCatalogQuality.freeFlow(toll)){freeFlow.add(passage);continue;}
   physical.add(passage);
  }
  // Access cabins may be on the connecting road, without a BR-116 step on this leg.
  if(geometry.roads().contains("BR-465"))for(var t:catalog.tolls()){
   if(!OfficialBlockingPlazas.blocking(t)||!TollSemantics.confirmedActive(t)||seen.contains(t.id())||
      !hasRoadEvidence(geometry,t,"BR-465"))continue;
   var accessPlaza=new NationalPlazaCatalog.Plaza(t.concession(),t.name(),"BR-465",t.uf(),t.kmMeters(),t.municipality(),
    t.type(),t.direction(),NationalPlazaCatalog.Status.ACTIVE,null,null,t.latitude(),t.longitude(),t.retrievedAt());
   var accessCatalog=new NationalPlazaCatalog.Catalog(List.of(accessPlaza),0,catalog.retrievedAt());
   for(var c:RouteCorridor.discoverPhysical(geometry,accessCatalog,day,baseTolerance)){
    physical.add(new Passage(t,c.distanceAlong(),c.offset()));seen.add(t.id());
   }
  }
  physical.sort(Comparator.comparingDouble(Passage::distanceAlong));
  var blockingReview=OfficialBlockingPlazas.review(geometry,physical);
  physical.removeIf(p->blockingReview.excluded().contains(p.toll().id())||blockingReview.pending().contains(p.toll().id()));
  for(var passage:physical){
   var toll=passage.toll();BigDecimal tariff=toll.verifiedTariff(1,day);
   if(OfficialRioSpLocations.hasLocation(toll)&&!OfficialRioSpLocations.tariffsAgreeAt(catalog,day))continue;
   if(tariff!=null){if(hasLocalRoadEvidence(geometry,passage))total=total.add(tariff);}
   else if(!toll.carExempt())missing++;
  }
  // A Free Flow catalog may contain several entry/exit relations for one gantry.
  // Show each geographic site once, without summing a relation as a fixed charge.
  var portals=new LinkedHashMap<String,Passage>();
  for(var candidate:RouteCorridor.discover(geometry,plazas,day,baseTolerance)){
   var p=candidate.plaza();var toll=byPlaza.get(key(p.name(),p.road(),p.uf(),p.kmMeters()));
   if(toll==null||!TollSemantics.active(toll)||!NationalCatalogQuality.freeFlow(toll)||!geometry.roads().contains(toll.road()))continue;
   if(OfficialDutraFreeFlow.metroPortal(toll)){
    var direction=RouteCorridor.inferDirectionFromCatalog(geometry,p,plazas);
    String published=NationalPlazaCatalog.norm(toll.direction());
    if(direction.isPresent()&&((published.equals("crescente")&&direction.get()==Cartografo.Direction.DECRESCENTE)||
      (published.equals("decrescente")&&direction.get()==Cartografo.Direction.CRESCENTE)))continue;
   }
   // Entry/exit tariff relations may share one gantry under different names.
   String site=toll.road()+"|"+toll.uf()+"|"+toll.latitude().replace(',','.')+"|"+toll.longitude().replace(',','.');
   var passage=new Passage(toll,candidate.distanceAlong(),candidate.offset());
   if(hasLocalRoadEvidence(geometry,passage)&&OfficialAnchietaImigrantesCatalog.matchesDirection(geometry,toll))portals.putIfAbsent(site,passage);
  }
  freeFlow.addAll(portals.values());
  BigDecimal fixedFlow=sections.total();int unresolved=0;
  for(var passage:freeFlow){
   if(OfficialDutraFreeFlow.covered(passage.toll(),sections))continue;
   var time=PassageClock.estimate(geometry,passage,departure);
   BigDecimal charge=time.isPresent()?FixedFreeFlowRules.chargeAt(geometry,passage,time.get()):
    departure!=null&&OfficialRioSantosFreeFlow.hasRule(passage.toll())?null:FixedFreeFlowRules.charge(geometry,passage,day);
   if(charge==null)unresolved++;else fixedFlow=fixedFlow.add(charge);
  }
  return new Simulation(physical,freeFlow,total,missing,fixedFlow,unresolved,sections,blockingReview);
 }
 public static Assessment simulateAndAssess(OpenRouting.Geometry geometry,NationalTollCatalog.Catalog catalog,LocalDate day){
  return assess(geometry,simulate(geometry,catalog,day),catalog,day);
 }
 public static Assessment assess(OpenRouting.Geometry geometry,Simulation simulation,NationalTollCatalog.Catalog catalog,LocalDate day){
  Objects.requireNonNull(geometry);Objects.requireNonNull(simulation);Objects.requireNonNull(catalog);Objects.requireNonNull(day);
  Set<String> blockers=new LinkedHashSet<>();
  if(geometry.roads().isEmpty())blockers.add("A rota não informa as rodovias por trecho. Confirme o percurso.");
  if(simulation.physical().isEmpty()&&simulation.freeFlow().isEmpty()&&!geometry.roads().isEmpty())
   blockers.add("Nenhum ponto de cobrança foi identificado na rota; cobertura local precisa de conferência.");
  if(simulation.physicalWithoutCarTariff()>0)
   blockers.add(simulation.physicalWithoutCarTariff()+" praça(s) física(s) sem tarifa de automóvel.");
  blockers.addAll(simulation.sections().blockers());
  blockers.addAll(simulation.blockingReview().blockers());
  if(simulation.freeFlowWithoutFixedRule()>0)
   blockers.add("Há "+simulation.freeFlowWithoutFixedRule()+" pórtico(s) Free Flow com regra ou tarifa pendente antes do total final.");
  if(!uncertainFreeFlow(geometry,catalog,day).isEmpty())
   blockers.add("Há referências Free Flow com localização ou trecho pendente de confirmação.");
  if(!RodoanelSpmarSections.estimate(geometry,day).isEmpty())
   blockers.add("Rodoanel SPMAR: confirmar as praças e alças dos trechos estimados antes do total final.");
  var unlocated=unlocatedOnRoads(geometry,catalog);
  if(!unlocated.isEmpty())
   blockers.add("Há "+unlocated.size()+" registro(s) nas rodovias da rota sem coordenadas válidas. A passagem precisa ser conferida.");
  if(!pendingDirection(geometry,catalog,day).isEmpty())
   blockers.add("Há praças próximas com sentido de cobrança pendente de confirmação.");
  if(!pendingStatus(geometry,catalog,day).isEmpty())
   blockers.add("Há pontos próximos com situação operacional pendente de confirmação.");

  Set<String> crossed=new HashSet<>();
  for(Passage passage:simulation.physical()){
   var toll=passage.toll();
   if(!hasLocalRoadEvidence(geometry,passage))
    blockers.add("Passagem não confirmada no trecho de "+toll.road()+": "+toll.name()+".");
   else crossed.add(toll.id());
   if(OfficialRioSpLocations.hasLocation(toll)&&!OfficialRioSpLocations.tariffsAgreeAt(catalog,day))
    blockers.add("Itatiaia: tarifas ou isenções divergentes entre os registros do mesmo local.");
  }
  for(Passage passage:simulation.freeFlow())if(Nova381Locations.find(passage.toll()).filter(Nova381Locations.Site::kmConflict).isPresent())
   blockers.add("Nova 381 João Monlevade: divergência de quilometragem entre o cadastro e a concessionária.");
  NationalCatalogQuality.Report quality=NationalCatalogQuality.inspect(catalog,day);
  for(NationalCatalogQuality.Issue issue:quality.issues())if(crossed.contains(issue.tollId())&&
   (issue.severity()==NationalCatalogQuality.Severity.BLOCKER||issue.kind()==NationalCatalogQuality.IssueKind.DUPLICATE_CANDIDATE))
   blockers.add(issue.detail());
  return new Assessment(simulation,blockers.isEmpty(),new ArrayList<>(blockers));
 }

 // Distant, rounded coordinates may discover candidates but never confirm a charge.
 public static boolean hasLocalRoadEvidence(OpenRouting.Geometry geometry,Passage passage){
  if(passage.offset()>MAX_CONFIRMED_OFFSET_METERS)return false;
  var toll=passage.toll();
  if(precision(toll.latitude())<4||precision(toll.longitude())<4)
   return OfficialMinasTollLocations.corroboratedStep(geometry,toll);
  if(hasRoadEvidence(geometry,toll,toll.road()))return true;
  if(OfficialBlockingPlazas.blocking(toll)&&hasRoadEvidence(geometry,toll,"BR-465"))return true;
  return OfficialMinasTollLocations.corroboratedStep(geometry,toll);
 }
 /** Checks the actual nearby road step, independently of the catalog road label. */
 public static boolean hasRoadEvidence(OpenRouting.Geometry geometry,NationalTollCatalog.Toll toll,String road){
  if(precision(toll.latitude())<4||precision(toll.longitude())<4)return false;
  try{
   var point=new GeoRouteMatcher.Coordinate(Double.parseDouble(toll.latitude().replace(',','.')),Double.parseDouble(toll.longitude().replace(',','.')));
   for(var step:geometry.steps()){
    if(!step.roads().contains(road))continue;
    var points=step.geometry();
    for(int i=1;i<points.size();i++){
     var a=points.get(i-1);var b=points.get(i);
     double dx=GeoRouteMatcher.x(a,b),dy=GeoRouteMatcher.y(a,b),len=Math.hypot(dx,dy);
     if(len==0||len>10_000d)continue;
     double x=GeoRouteMatcher.x(a,point),y=GeoRouteMatcher.y(a,point);
     double t=Math.max(0d,Math.min(1d,(x*dx+y*dy)/(len*len)));
     if(Math.hypot(x-t*dx,y-t*dy)<=MAX_CONFIRMED_OFFSET_METERS)return true;
    }
   }
  }catch(IllegalArgumentException ignored){ /* No valid coordinate means no confirmation. */ }
  return false;
 }
 private static int precision(String raw){
  int dot=Math.max(raw.lastIndexOf('.'),raw.lastIndexOf(','));return dot<0?0:raw.length()-dot-1;
 }

 /** Rounded coordinates can match a wide corridor. Keep these leads out of the passage list. */
 public static List<NationalTollCatalog.Toll> uncertainFreeFlow(OpenRouting.Geometry geometry,NationalTollCatalog.Catalog catalog,LocalDate day){
  var byKey=new HashMap<String,NationalTollCatalog.Toll>();
  for(var t:catalog.tolls())byKey.putIfAbsent(key(t.name(),t.road(),t.uf(),t.kmMeters()),t);
  var pending=new LinkedHashMap<String,NationalTollCatalog.Toll>();
  var plazas=NationalTollCatalog.toPlazaCatalog(catalog);
  for(var c:RouteCorridor.discover(geometry,plazas,day,150)){
   var p=c.plaza();var t=byKey.get(key(p.name(),p.road(),p.uf(),p.kmMeters()));
   if(t==null||!TollSemantics.active(t)||!NationalCatalogQuality.freeFlow(t)||!geometry.roads().contains(t.road()))continue;
   if(!hasLocalRoadEvidence(geometry,new Passage(t,c.distanceAlong(),c.offset())))pending.putIfAbsent(t.id(),t);
  }
  return List.copyOf(pending.values());
 }

 /** Road membership alone is a lead. These records must never enter the charged subtotal. */
 public static List<NationalTollCatalog.Toll> unlocatedOnRoads(OpenRouting.Geometry geometry,NationalTollCatalog.Catalog catalog){
  var roads=new HashSet<>(geometry.roads());
  return catalog.tolls().stream()
   .filter(t->roads.contains(t.road())&&TollSemantics.active(t)&&!NationalCatalogQuality.nonCharge(t))
   .filter(t->OfficialRioSpLocations.possiblyNear(geometry,t))
   .filter(t->{
    var p=new NationalPlazaCatalog.Plaza(t.concession(),t.name(),t.road(),t.uf(),t.kmMeters(),t.municipality(),
     t.type(),t.direction(),NationalPlazaCatalog.Status.ACTIVE,t.validTo(),null,t.latitude(),t.longitude(),t.retrievedAt());
    return GeoRouteMatcher.coordinate(p).isEmpty();
   }).sorted(Comparator.comparing(NationalTollCatalog.Toll::road).thenComparingInt(NationalTollCatalog.Toll::kmMeters)).toList();
 }

 public static List<NationalTollCatalog.Toll> pendingDirection(OpenRouting.Geometry geometry,NationalTollCatalog.Catalog catalog,LocalDate day){
  var byKey=new HashMap<String,NationalTollCatalog.Toll>();
  for(var t:catalog.tolls())byKey.putIfAbsent(key(t.name(),t.road(),t.uf(),t.kmMeters()),t);
  var result=new LinkedHashMap<String,NationalTollCatalog.Toll>();
  var plazas=NationalTollCatalog.toPlazaCatalog(catalog);
  for(var c:RouteCorridor.discover(geometry,plazas,day,150)){
   var p=c.plaza();var k=key(p.name(),p.road(),p.uf(),p.kmMeters());var t=byKey.get(k);
   if(t==null||c.offset()>MAX_CONFIRMED_OFFSET_METERS||!TollSemantics.active(t)||NationalCatalogQuality.freeFlow(t)||
      NationalCatalogQuality.nonCharge(t)||!geometry.roads().contains(t.road()))continue;
   String d=NationalPlazaCatalog.norm(t.direction()).replace('_',' ');
   boolean both=Set.of("ambos","both","dois sentidos","crescente decrescente","decrescente crescente",
      "crescente e decrescente","decrescente e crescente").contains(d);
   boolean one=Set.of("crescente","decrescente").contains(d);
   if(!both&&(!one||RouteCorridor.inferDirectionFromCatalog(geometry,p,plazas).isEmpty()))result.putIfAbsent(k,t);
  }
  return List.copyOf(result.values());
 }

 public static List<NationalTollCatalog.Toll> pendingStatus(OpenRouting.Geometry geometry,NationalTollCatalog.Catalog catalog,LocalDate day){
  var ids=new HashSet<String>();var pending=new ArrayList<NationalTollCatalog.Toll>();
  var byKey=new HashMap<String,NationalTollCatalog.Toll>();
  for(var t:catalog.tolls())byKey.putIfAbsent(key(t.name(),t.road(),t.uf(),t.kmMeters()),t);
  for(var c:RouteCorridor.discover(geometry,NationalTollCatalog.toPlazaCatalog(catalog),day,150)){
   var p=c.plaza();
   if(!geometry.roads().contains(p.road()))continue;
   var t=byKey.get(key(p.name(),p.road(),p.uf(),p.kmMeters()));
   if(t!=null&&TollSemantics.active(t)&&!TollSemantics.confirmedActive(t)&&TollSemantics.kind(t)!=TollSemantics.Kind.NON_CHARGE&&ids.add(t.id()))
    pending.add(t);
  }
  return List.copyOf(pending);
 }

 private static String key(String name,String road,String uf,int km){
  return NationalPlazaCatalog.norm(name)+"|"+road+"|"+uf+"|"+km;
 }
}
