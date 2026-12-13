package br.com.pontopedagio.core;
import java.time.*;
import java.util.*;
/** Geography contract. A route candidate is not a claim that it was driven. */
public final class Cartografo {
 private Cartografo(){}
 public enum Direction { CRESCENTE, DECRESCENTE }
 public enum Charge { BOTH, CRESCENTE, DECRESCENTE }
 public enum Kind { CABINE, FREE_FLOW }
 public record Plaza(String id,String name,String road,String state,String municipality,int kmMeters, String concession,Kind kind,Charge charge,String source){
  public Plaza{for(String s:List.of(id,name,road,state,municipality,concession,source))if(s.isBlank())throw new IllegalArgumentException("Praça incompleta");if(kmMeters<0)throw new IllegalArgumentException("KM inválido");Objects.requireNonNull(kind);Objects.requireNonNull(charge);}
  public boolean charges(Direction d){return charge==Charge.BOTH||charge.name().equals(d.name());}
 }
 /** Distances refer to a mapped route, not the numeric road kilometer. */
 public record Crossing(Plaza plaza,Direction direction,int accumulatedMeters,Duration elapsed){
  public Crossing{Objects.requireNonNull(plaza);Objects.requireNonNull(direction);Objects.requireNonNull(elapsed);if(accumulatedMeters<0||elapsed.isNegative()||!plaza.charges(direction))throw new IllegalArgumentException("Passagem incompatível");}
 }
 public record Route(String id,String origin,String destination,int distanceMeters,Duration duration,List<Crossing> crossings,String evidence,boolean complete){
  public Route{crossings=List.copyOf(crossings);for(String s:List.of(id,origin,destination,evidence))if(s.isBlank())throw new IllegalArgumentException("Rota incompleta");if(distanceMeters<0||duration.isNegative())throw new IllegalArgumentException("Distância ou duração inválida");int last=-1;Duration previous=Duration.ZERO;for(var c:crossings){if(c.accumulatedMeters()<last||c.accumulatedMeters()>distanceMeters||c.elapsed().compareTo(previous)<0||c.elapsed().compareTo(duration)>0)throw new IllegalArgumentException("Sequência inválida");last=c.accumulatedMeters();previous=c.elapsed();}}
 }
 public interface Provider {List<Route> alternatives(String origin,String destination,LocalDate travelDate)throws Exception;}
 public record Match(Extractor.Transaction transaction,Crossing crossing){}
 public record Hypothesis(String routeId,List<Match> matches,boolean requiresConfirmation){
  public Hypothesis{matches=List.copyOf(matches);}
 }
 /** Exact count is necessary but not sufficient; never chooses the most expensive route. */
 public static Optional<Hypothesis> suggest(Route route,List<Extractor.Transaction> tx){
  if(!route.complete()||tx.size()!=route.crossings().size())return Optional.empty();
  var sorted=tx.stream().sorted(Comparator.comparing(Extractor.Transaction::time)).collect(java.util.stream.Collectors.toList());var matches=new ArrayList<Match>();
  for(int i=0;i<sorted.size();i++){
   var t=sorted.get(i);var c=route.crossings().get(i);
   if(t.kind()==Extractor.Kind.NON_TOLL||t.debitCents()<0)return Optional.empty();
   matches.add(new Match(t,c));
  }
  return Optional.of(new Hypothesis(route.id(),matches,true));
 }
 public record Estimated(Crossing crossing,LocalDateTime time){}
 public static List<Estimated> estimate(Route route,LocalDateTime actualDeparture){
  if(!route.complete())throw new IllegalStateException("Rota incompleta");
  var out=new ArrayList<Estimated>();for(var c:route.crossings()){var t=actualDeparture.plus(c.elapsed());int delta=(t.getMinute()+2)/5*5-t.getMinute();out.add(new Estimated(c,t.plusMinutes(delta).withSecond(0).withNano(0)));}return List.copyOf(out);
 }
}
