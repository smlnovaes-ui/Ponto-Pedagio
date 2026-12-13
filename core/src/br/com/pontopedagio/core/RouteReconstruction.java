package br.com.pontopedagio.core;
import java.time.*;
import java.util.*;
/** Reconstruct only from explicitly attributed route legs, never from straight lines or a guessed speed. */
public final class RouteReconstruction {
 private RouteReconstruction(){}
 public record TimedSegment(GeoRouteMatcher.Segment geometry,Duration duration){
  public TimedSegment{Objects.requireNonNull(geometry);Objects.requireNonNull(duration);if(duration.isNegative()||duration.isZero()||duration.compareTo(Duration.ofHours(12))>0)throw new IllegalArgumentException("Duração");}
 }
 public record Leg(String id,List<TimedSegment> segments,String evidence,boolean covered){
  public Leg{segments=List.copyOf(segments);if(id==null||id.isBlank()||evidence==null||evidence.isBlank()||segments.isEmpty())throw new IllegalArgumentException("Trecho incompleto");}
 }
 public enum Status { CANDIDATE, PENDING }
 public record Result(Status status,List<Cartografo.Estimated> passages,List<String> pending){public Result{passages=List.copyOf(passages);pending=List.copyOf(pending);}}
 public static Result reconstruct(Leg leg,NationalPlazaCatalog.Catalog catalog,Map<NationalPlazaCatalog.Plaza,Cartografo.Plaza> verified,LocalDateTime departure,double tolerance){
  if(!leg.covered()||departure==null)return new Result(Status.PENDING,List.of(),List.of("Cobertura ou saída pendente"));
  var pending=new ArrayList<String>();var segments=new ArrayList<GeoRouteMatcher.Segment>();double total=0;var offsets=new ArrayList<Double>();
  for(var timed:leg.segments()){
   var s=timed.geometry();if(!segments.isEmpty()&&!segments.get(segments.size()-1).b().equals(s.a()))return new Result(Status.PENDING,List.of(),List.of("Geometria descontínua"));
   double length=Math.hypot(GeoRouteMatcher.x(s.a(),s.b()),GeoRouteMatcher.y(s.a(),s.b()));
   if(length<=0||length>10000)return new Result(Status.PENDING,List.of(),List.of("Segmento sem geometria suficientemente detalhada"));
   offsets.add(total);total+=length;segments.add(s);
  }
  var spatial=GeoRouteMatcher.match(segments,catalog,departure.toLocalDate(),tolerance);
  if(spatial.invalid()>0||spatial.ambiguous()>0)return new Result(Status.PENDING,List.of(),List.of("Coordenadas ou cruzamentos pendentes"));
  if(spatial.hits().isEmpty())return new Result(Status.PENDING,List.of(),List.of("Ausência de cruzamentos não comprovada"));
  var hypothesis=GeoSequence.hypothesis(leg.id(),spatial,verified);
  if(hypothesis.isEmpty())return new Result(Status.PENDING,List.of(),List.of("Identidade geográfica pendente"));
  var out=new ArrayList<Cartografo.Estimated>();
  for(int k=0;k<spatial.hits().size();k++){
   var h=spatial.hits().get(k);var p=hypothesis.get().points().get(k);int j=offsets.size()-1;
   while(j>0&&offsets.get(j)>h.distanceAlong())j--;
   Duration elapsed=Duration.ZERO;for(int i=0;i<j;i++)elapsed=elapsed.plus(leg.segments().get(i).duration());
   double end=j+1<offsets.size()?offsets.get(j+1):total;
   double ratio=Math.max(0,Math.min(1,(h.distanceAlong()-offsets.get(j))/(end-offsets.get(j))));
   elapsed=elapsed.plusMillis(Math.round(leg.segments().get(j).duration().toMillis()*ratio));
   var time=departure.plus(elapsed);if(!time.toLocalDate().equals(departure.toLocalDate()))pending.add("Confirmar vigência e situação na data de passagem: "+time.toLocalDate());
   var rounded=time.plusMinutes((time.getMinute()+2)/5*5-time.getMinute()).withSecond(0).withNano(0);
   out.add(new Cartografo.Estimated(new Cartografo.Crossing(p.plaza(),p.direction(),(int)Math.round(h.distanceAlong()),elapsed),rounded));
  }
  return new Result(pending.isEmpty()?Status.CANDIDATE:Status.PENDING,out,pending);
 }
}
