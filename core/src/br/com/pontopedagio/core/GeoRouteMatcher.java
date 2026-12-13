package br.com.pontopedagio.core;
import java.util.*;
import java.time.*;
/** Offline spatial matching. Only a hypothesis, never proof of a toll passage. */
public final class GeoRouteMatcher {
 private GeoRouteMatcher(){}
 public record Coordinate(double lat,double lon){
  public Coordinate{if(!Double.isFinite(lat)||!Double.isFinite(lon)||lat< -90||lat>90||lon< -180||lon>180)throw new IllegalArgumentException("Coordenada");}
 }
 public record Segment(Coordinate a,Coordinate b,String road,String uf,Cartografo.Direction direction){
  public Segment{road=NationalPlazaCatalog.normalizeRoad(road);Objects.requireNonNull(direction);Objects.requireNonNull(a);Objects.requireNonNull(b);}
 }
 public record Hit(NationalPlazaCatalog.Plaza plaza,double distanceAlong,double offset,Cartografo.Direction direction){}
 public record Result(List<Hit> hits,int invalid,int ambiguous,int inactive){public Result{hits=List.copyOf(hits);}}
 public static Optional<Coordinate> coordinate(NationalPlazaCatalog.Plaza p){
  try{var c=new Coordinate(Double.parseDouble(p.latitude().replace(',','.')),Double.parseDouble(p.longitude().replace(',','.')));
   return c.lat()>=-34&&c.lat()<=6&&c.lon()>=-74&&c.lon()<=-28?Optional.of(c):Optional.empty();
  }catch(RuntimeException e){return Optional.empty();}
 }
 static double x(Coordinate a,Coordinate b){return (b.lon()-a.lon())*111195*Math.cos(Math.toRadians(a.lat()));}
 static double y(Coordinate a,Coordinate b){return (b.lat()-a.lat())*111195;}
 public static Result match(List<Segment> segments,NationalPlazaCatalog.Catalog catalog,LocalDate date,double tolerance){
  if(!Double.isFinite(tolerance)||tolerance<=0||tolerance>150||segments.size()>100000)throw new IllegalArgumentException("Limite");
  var hits=new ArrayList<Hit>();int invalid=0,ambiguous=0,inactive=0;
  for(var p:catalog.plazas()){
   var c=coordinate(p);if(c.isEmpty()){invalid++;continue;}
   if(p.deactivation()!=null&&!date.isBefore(p.deactivation())||p.status()!=NationalPlazaCatalog.Status.ACTIVE){inactive++;continue;}
   var choices=new ArrayList<Hit>();double accumulated=0;
   for(var s:segments){
    double dx=x(s.a(),s.b()),dy=y(s.a(),s.b()),len=Math.hypot(dx,dy);
    String dir=StatementGeography.normalize(p.direction());
    boolean charge=dir.equals("crescente decrescente")||dir.equals("decrescente crescente")||dir.equals(s.direction().name().toLowerCase(Locale.ROOT));
    if(len>0&&len<=10000&&s.road().equals(p.road())&&s.uf().equals(p.uf())&&charge){
     double px=x(s.a(),c.get()),py=y(s.a(),c.get()),t=(px*dx+py*dy)/(len*len);
     if(t>=0&&t<=1){double off=Math.hypot(px-t*dx,py-t*dy);if(off<=tolerance)choices.add(new Hit(p,accumulated+t*len,off,s.direction()));}
    }
    accumulated+=len;
   }
   choices.sort(Comparator.comparingDouble(Hit::offset));
   if(!choices.isEmpty()){var best=choices.get(0);if(choices.stream().anyMatch(h->Math.abs(h.distanceAlong()-best.distanceAlong())>2*tolerance)){ambiguous++;continue;}hits.add(best);}
  }
  hits.sort(Comparator.comparingDouble(Hit::distanceAlong));return new Result(hits,invalid,ambiguous,inactive);
 }
}
