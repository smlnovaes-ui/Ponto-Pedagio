package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

/**
 * Tariff work starts with the simulator's own passages. Unlocated or ambiguous
 * catalog entries are research leads only. This class never edits the catalog.
 */
public final class RouteTariffConference {
 private RouteTariffConference() {}
 public static final String CAR = "Passeio (2 eixos)";
 public enum Status {
  CATALOG_OFFICIAL, CROSS_CHECKED, EXEMPT, PENDING_TARIFF,
  PENDING_PASSAGE, PENDING_FLOW_RULE, CONFLICT
 }
 public enum Owner { CARTOGRAFO, PESQUISADOR }
 public record Task(Owner owner,String leg,String tollId,String road,String uf,
                    int kmMeters,String publishedDirection,LocalDate date,String category,Status issue,String instruction) {}
 public record Row(NationalTollCatalog.Toll toll, Status status, BigDecimal amount,
                   String reason, List<Pesquisador.Evidence> evidence) {
  public Row { evidence=List.copyOf(evidence); }
 }
 public record Leg(String label,List<Row> rows,List<String> blockers,BigDecimal motorTotal) {
  public Leg { rows=List.copyOf(rows);blockers=List.copyOf(blockers);Objects.requireNonNull(motorTotal); }
  /** A catalog total is usable only if the simulator and every row agree. */
  public Optional<BigDecimal> fixedTotal() {
   if(!blockers.isEmpty()||rows.stream().anyMatch(r->r.status()!=Status.CATALOG_OFFICIAL
     &&r.status()!=Status.CROSS_CHECKED&&r.status()!=Status.EXEMPT))return Optional.empty();
   var total=rows.stream().map(Row::amount).filter(Objects::nonNull)
     .reduce(BigDecimal.ZERO,BigDecimal::add);
   return total.compareTo(motorTotal)==0?Optional.of(total):Optional.empty();
  }
  /** Every catalog-only value still needs an independent evidence check. */
  public List<Row> researchTasks() {
   return rows.stream().filter(r->r.status()!=Status.CROSS_CHECKED&&r.status()!=Status.EXEMPT).toList();
  }
  public List<Task> tasks(LocalDate day) {
   var tasks=new ArrayList<Task>();
   for(var row:researchTasks()){
    var t=row.toll();
    boolean geography=row.status()==Status.PENDING_PASSAGE;
    tasks.add(new Task(geography?Owner.CARTOGRAFO:Owner.PESQUISADOR,label,t.id(),
      t.road(),t.uf(),t.kmMeters(),t.direction(),day,CAR,row.status(),geography
      ?"Confirmar localização, sentido e passagem no percurso selecionado"
      :NationalCatalogQuality.freeFlow(t)&&t.road().equals("BR-116")&&t.uf().equals("SP")
       ?"Conferir pista expressa, entrada, saída, horário, isenção Arujá e tabela ANTT 298/2026: "+OfficialDutraFreeFlow.SOURCE
       :"Conferir tarifa integral, categoria, sentido, vigência e regra de cobrança em fontes oficiais"));
   }
   return List.copyOf(tasks);
  }
 }
 public record Result(List<Leg> legs) {
  public Result { legs=List.copyOf(legs); }
 }
 public static Result inspect(OpenRouting.Geometry outbound,OpenRouting.Geometry inbound,
   NationalTollCatalog.Catalog catalog,LocalDate day,List<Pesquisador.Evidence> evidence,
   Map<String,String> confirmedScopes) {
  Objects.requireNonNull(outbound);Objects.requireNonNull(catalog);Objects.requireNonNull(day);
  evidence=List.copyOf(evidence);confirmedScopes=Map.copyOf(confirmedScopes);
  var legs=new ArrayList<Leg>();
  legs.add(inspectLeg("Ida",outbound,catalog,day,evidence,confirmedScopes));
  if(inbound!=null)legs.add(inspectLeg("Retorno",inbound,catalog,day,evidence,confirmedScopes));
  return new Result(legs);
 }
 public static Result inspect(OpenRouting.Geometry outbound,OpenRouting.Geometry inbound,
   NationalTollCatalog.Catalog catalog,LocalDate day) {
  return inspect(outbound,inbound,catalog,day,List.of(),Map.of());
 }
 private static Leg inspectLeg(String label,OpenRouting.Geometry geometry,NationalTollCatalog.Catalog catalog,
   LocalDate day,List<Pesquisador.Evidence> evidence,Map<String,String> scopes) {
  var assessment=TollRouteSimulator.simulateAndAssess(geometry,catalog,day);
  var simulation=assessment.simulation();
  var plazas=NationalTollCatalog.toPlazaCatalog(catalog);
  var rows=new ArrayList<Row>();var seen=new HashSet<String>();
  var passages=new ArrayList<TollRouteSimulator.Passage>();
  passages.addAll(simulation.physical());passages.addAll(simulation.freeFlow());
  passages.sort(Comparator.comparingDouble(TollRouteSimulator.Passage::distanceAlong));
  for(var passage:passages) {
   var t=passage.toll().at(day);if(!seen.add(t.id()))continue;
   if(!TollRouteSimulator.hasLocalRoadEvidence(geometry,passage)) {
    rows.add(new Row(t,Status.PENDING_PASSAGE,null,"Confirmar passagem no trecho",List.of()));continue;
   }
   boolean flow=NationalCatalogQuality.freeFlow(t);
   BigDecimal amount=flow?FixedFreeFlowRules.charge(geometry,passage,day):t.verifiedTariff(1,day);
   var match=plazas.plazas().stream().filter(p->p.name().equals(t.name())&&p.road().equals(t.road())
     &&p.uf().equals(t.uf())&&p.kmMeters()==t.kmMeters()&&p.concession().equals(t.concession())).findFirst();
   var direction=match.flatMap(p->RouteCorridor.inferDirectionFromCatalog(geometry,p,plazas));
   if(direction.isPresent()&&match.isPresent()&&t.sourceUrl()!=null&&!t.sourceUrl().isBlank()
      &&!t.concession().isBlank()&&!t.municipality().isBlank()) {
    var d=direction.get();
    var p=new Cartografo.Plaza(t.id(),t.name(),t.road(),t.uf(),t.municipality(),t.kmMeters(),
      t.concession(),flow?Cartografo.Kind.FREE_FLOW:Cartografo.Kind.CABINE,
      Cartografo.Charge.valueOf(d.name()),t.sourceUrl());
    var crossing=new Cartografo.Crossing(p,d,0,Duration.ZERO);
    var decision=Pesquisador.validate(crossing,CAR,day,evidence,scopes.getOrDefault(t.id(),""));
    if(decision.status()==Pesquisador.Status.CONFLICT ||
      (decision.status()==Pesquisador.Status.VALIDATED&&amount!=null&&
       amount.compareTo(BigDecimal.valueOf(decision.cents(),2))!=0)) {
     rows.add(new Row(t,Status.CONFLICT,null,"Fontes ou catálogo divergem",decision.evidence()));continue;
    }
    if(decision.status()==Pesquisador.Status.VALIDATED&&amount!=null) {
     rows.add(new Row(t,Status.CROSS_CHECKED,amount,decision.reason(),decision.evidence()));continue;
    }
   }
   if(flow&&amount==null)rows.add(new Row(t,Status.PENDING_FLOW_RULE,null,"Confirmar regra de cobrança do pórtico",List.of()));
   else if(!flow&&t.carExempt())rows.add(new Row(t,Status.EXEMPT,null,"Isenção registrada",List.of()));
   else if(amount==null)rows.add(new Row(t,Status.PENDING_TARIFF,null,"Tarifa oficial vigente pendente",List.of()));
   else rows.add(new Row(t,Status.CATALOG_OFFICIAL,amount,"Tarifa oficial do catálogo",List.of()));
  }
  // These records are not confirmed passages and must never enter the total.
  var leads=new ArrayList<NationalTollCatalog.Toll>();
  for(var lead:RouteCoverageResearch.find(geometry,catalog,day))leads.add(lead.toll());
  leads.addAll(TollRouteSimulator.pendingDirection(geometry,catalog,day));
  leads.addAll(TollRouteSimulator.pendingStatus(geometry,catalog,day));
  leads.addAll(TollRouteSimulator.uncertainFreeFlow(geometry,catalog,day));
  for(var t:leads)if(seen.add(t.id()))
   rows.add(new Row(t,Status.PENDING_PASSAGE,null,"Localização, sentido ou situação operacional pendente",List.of()));
  var blockers=new ArrayList<>(assessment.blockers());
  if(rows.stream().anyMatch(r->r.status()==Status.CONFLICT))blockers.add("Divergência tarifária exige revisão.");
  if(rows.stream().anyMatch(r->r.status()==Status.PENDING_PASSAGE))blockers.add("Há passagens candidatas a conferir.");
  return new Leg(label,rows,blockers,simulation.confirmedTotal());
 }
}
