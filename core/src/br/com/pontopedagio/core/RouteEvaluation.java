package br.com.pontopedagio.core;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

/** Repeatable route checks. Smoke checks do not establish real-world ground truth. */
public final class RouteEvaluation {
 private RouteEvaluation(){}
 public record Expected(List<String> orderedIds,BigDecimal total,boolean ready){
  public Expected{orderedIds=List.copyOf(orderedIds);Objects.requireNonNull(total);}
 }
 public record Check(String name,boolean passed,String detail){}
 public record Report(List<Check> checks){
  public Report{checks=List.copyOf(checks);}
  public long passed(){return checks.stream().filter(Check::passed).count();}
  public String summary(){
   var out=new StringBuilder(passed()+"/"+checks.size()+" verificações aprovadas");
   for(var c:checks)if(!c.passed())out.append("\n").append(c.name()).append(" · ").append(c.detail());
   return out.toString();
  }
 }
 public static List<String> ids(TollRouteSimulator.Simulation s){
  var passages=new ArrayList<TollRouteSimulator.Passage>();passages.addAll(s.physical());passages.addAll(s.freeFlow());
  passages.sort(Comparator.comparingDouble(TollRouteSimulator.Passage::distanceAlong));
  return passages.stream().map(p->p.toll().id()).toList();
 }
 public static Check compare(String name,OpenRouting.Geometry geometry,NationalTollCatalog.Catalog catalog,LocalDate day,Expected expected){
  try{
   var assessment=TollRouteSimulator.simulateAndAssess(geometry,catalog,day);var s=assessment.simulation();
   var actual=ids(s);boolean ok=actual.equals(expected.orderedIds())&&s.confirmedTotal().compareTo(expected.total())==0&&
    assessment.readyForFixedTotal()==expected.ready();
   return new Check(name,ok,ok?"":"Pontos, subtotal ou bloqueio divergentes · "+actual+" · "+s.confirmedTotal()+" · "+assessment.blockers());
  }catch(RuntimeException e){return new Check(name,false,"Falha na simulação");}
 }
 public static final List<String> CACHED_DESTINATIONS=List.of("Santos/SP","Belo Horizonte/MG","São Paulo/SP",
  "Poços de Caldas/MG","Juiz de Fora/MG","Vitória/ES");
 /** Cached real geometries, checked for invariants and one documented Dutra portal count. */
 public static Report cachedSmoke(LocalRouteCache.Reader reader,NationalTollCatalog.Catalog catalog,LocalDate day){
  var checks=new ArrayList<Check>();
  for(String dest:CACHED_DESTINATIONS){
   var trip=LocalRouteCache.roundTrip("Lorena/SP",dest,reader);
   for(boolean outbound:List.of(true,false)){
    String label=dest+(outbound?" · ida":" · volta");
    try{
     if(trip.isEmpty())throw new IllegalStateException();
     var leg=outbound?trip.get().outbound():trip.get().inbound();
     var geometry=leg.alternatives().get(0);var assessment=TollRouteSimulator.simulateAndAssess(geometry,catalog,day);
     var s=assessment.simulation();var ids=ids(s);
     boolean ok=!geometry.roads().isEmpty()&&new HashSet<>(ids).size()==ids.size()&&s.confirmedTotal().signum()>=0;
     if(dest.equals("São Paulo/SP")){
      String dir=outbound?"Crescente":"Decrescente";
      ok&=s.freeFlow().size()==5&&s.freeFlow().stream().allMatch(p->p.toll().direction().equals(dir));
     }
     checks.add(new Check(label,ok,ok?"":"Geometria, duplicidade ou sentido divergente"));
    }catch(RuntimeException e){checks.add(new Check(label,false,"Rota indisponível ou inválida"));}
   }
  }
  return new Report(checks);
 }
}
