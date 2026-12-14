package br.com.pontopedagio.core;
import java.util.*;
/** Conservative intersection of a statement with geographically plausible route corridors.
 * Does not infer direction, pass count, official tariff or final assignment. */
public final class RouteStatementHints {
 private RouteStatementHints(){}
 public enum Status { CORRIDOR_CANDIDATE, AMBIGUOUS, NOT_IDENTIFIED, NOT_IN_CORRIDOR, CONFLICT }
 public record Hint(String id,Status status,List<Integer> positions){public Hint{positions=List.copyOf(positions);}}
 public record Result(List<Hint> hints,boolean sequenceCompatible){public Result{hints=List.copyOf(hints);}}
 public static Result inspect(List<Extractor.Transaction> records,List<RouteInvestigation.Leg> legs,NationalPlazaCatalog.Catalog catalog){
  if(records.size()>200||legs.size()>2)throw new IllegalArgumentException("Limite de correlação");
  var points=new ArrayList<RouteCorridor.Candidate>();for(var leg:legs)points.addAll(leg.plazas());if(points.size()>200)throw new IllegalArgumentException("Corredor extenso");
  var ordered=new ArrayList<>(records);ordered.sort(Comparator.comparing(Extractor.Transaction::time).thenComparing(Extractor.Transaction::id));
  var hints=new ArrayList<Hint>();int last=-1;boolean compatible=true;var times=new HashSet<java.time.LocalDateTime>();var ids=new HashSet<String>();
  for(var t:ordered){
   if(!ids.add(t.id())||!times.add(t.time()))compatible=false;
   var match=StatementGeography.match(t,catalog);
   if(match.status()==StatementGeography.Status.CONFLICT){hints.add(new Hint(t.id(),Status.CONFLICT,List.of()));compatible=false;continue;}
   if(match.candidates().isEmpty()){hints.add(new Hint(t.id(),Status.NOT_IDENTIFIED,List.of()));compatible=false;continue;}
   var positions=new ArrayList<Integer>();boolean repeated=false;
   for(int j=0;j<points.size();j++)if(match.candidates().contains(points.get(j).plaza())){positions.add(j);repeated|=points.get(j).repeated();}
   if(positions.isEmpty()){hints.add(new Hint(t.id(),Status.NOT_IN_CORRIDOR,List.of()));compatible=false;continue;}
   int next=-1;for(int pos:positions)if(pos>last){next=pos;break;}
   if(next<0){compatible=false;}else{last=next;}
   hints.add(new Hint(t.id(),positions.size()==1&&!repeated?Status.CORRIDOR_CANDIDATE:Status.AMBIGUOUS,positions));
  }
  return new Result(hints,compatible&&!ordered.isEmpty());
 }
}
