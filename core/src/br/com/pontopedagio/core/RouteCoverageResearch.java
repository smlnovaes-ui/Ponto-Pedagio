package br.com.pontopedagio.core;

import java.time.LocalDate;
import java.util.*;

/**
 * Cartógrafo's second pass: look for unlocated toll records between geographically
 * corroborated kilometre markers on a continuous road. These are research leads,
 * never proof of crossing or permission to charge.
 */
public final class RouteCoverageResearch {
 private RouteCoverageResearch() {}
 public record Lead(NationalTollCatalog.Toll toll, Cartografo.Direction direction,
                    int startKmMeters, int endKmMeters) {}
 private record Anchor(String road,String uf,int km,double along) {}
 private record Span(double start,double end,Set<String> roads) {}

 private static double distance(GeoRouteMatcher.Coordinate a,GeoRouteMatcher.Coordinate b) {
  return Math.hypot(GeoRouteMatcher.x(a,b),GeoRouteMatcher.y(a,b));
 }
 private static String key(String name,String road,String uf,int km) {
  return NationalPlazaCatalog.norm(name)+"|"+road+"|"+uf+"|"+km;
 }
 private static boolean located(NationalTollCatalog.Toll t) {
  try {
   new GeoRouteMatcher.Coordinate(Double.parseDouble(t.latitude().replace(',','.')),
       Double.parseDouble(t.longitude().replace(',','.')));
   return true;
  } catch(RuntimeException e) { return false; }
 }
 private static List<Span> continuousSteps(OpenRouting.Geometry geometry) {
  if(geometry.steps().isEmpty()) return List.of();
  var spans=new ArrayList<Span>(); double pos=0;
  GeoRouteMatcher.Coordinate previous=geometry.points().get(0);
  for(var step:geometry.steps()) {
   var points=step.geometry();
   if(points.isEmpty()) return List.of();
   if(distance(previous,points.get(0))>150) return List.of();
   double length=0;
   for(int i=1;i<points.size();i++) {
    double d=distance(points.get(i-1),points.get(i));
    if(d>10000) return List.of();
    length+=d;
   }
   if(length>0) spans.add(new Span(pos,pos+length,step.roads()));
   pos+=length;previous=points.get(points.size()-1);
  }
  if(distance(previous,geometry.points().get(geometry.points().size()-1))>150) return List.of();
  double whole=0;
  for(int i=1;i<geometry.points().size();i++) whole+=distance(geometry.points().get(i-1),geometry.points().get(i));
  if(whole<=0||Math.abs(pos-whole)>Math.max(150,whole*.01)) return List.of();
  return spans;
 }
 private static boolean continuous(List<Span> spans,String road,double a,double b) {
  if(spans.isEmpty()||a>=b||b>spans.get(spans.size()-1).end()+1) return false;
  for(var span:spans) if(span.end()>a+1&&span.start()<b-1&&!span.roads().contains(road)) return false;
  return true;
 }
 private static boolean charges(String raw,Cartografo.Direction d) {
  String n=NationalPlazaCatalog.norm(raw).replace('_',' ').strip();
  return Set.of("ambos","both","dois sentidos","crescente e decrescente","decrescente e crescente",
    "crescente decrescente","decrescente crescente").contains(n)
    || n.equals(d==Cartografo.Direction.CRESCENTE?"crescente":"decrescente");
 }
 public static List<Lead> find(OpenRouting.Geometry geometry,NationalTollCatalog.Catalog catalog,LocalDate day) {
  Objects.requireNonNull(geometry);Objects.requireNonNull(catalog);Objects.requireNonNull(day);
  var spans=continuousSteps(geometry);
  if(spans.isEmpty()) return List.of();
  var byKey=new HashMap<String,NationalTollCatalog.Toll>();
  for(var t:catalog.tolls()) byKey.putIfAbsent(key(t.name(),t.road(),t.uf(),t.kmMeters()),t);
  var plazas=NationalTollCatalog.toPlazaCatalog(catalog);
  var anchors=new LinkedHashMap<String,List<Anchor>>();
  for(var c:RouteCorridor.discover(geometry,plazas,day,150)) {
   var p=c.plaza();var t=byKey.get(key(p.name(),p.road(),p.uf(),p.kmMeters()));
   if(t==null||!TollSemantics.active(t)||!located(t)||!geometry.roads().contains(t.road())) continue;
   if(!TollRouteSimulator.hasLocalRoadEvidence(geometry,new TollRouteSimulator.Passage(t,c.distanceAlong(),c.offset()))) continue;
   var list=anchors.computeIfAbsent(t.road()+"|"+t.uf(),k->new ArrayList<>());
   if(list.stream().noneMatch(a->a.km()==t.kmMeters()))
    list.add(new Anchor(t.road(),t.uf(),t.kmMeters(),c.distanceAlong()));
  }
  var result=new LinkedHashMap<String,Lead>();
  for(var group:anchors.values()) {
   group.sort(Comparator.comparingDouble(Anchor::along));
   for(int i=1;i<group.size();i++) {
    var a=group.get(i-1);var b=group.get(i);
    if(a.km()==b.km()||!continuous(spans,a.road(),a.along(),b.along())) continue;
    var direction=b.km()>a.km()?Cartografo.Direction.CRESCENTE:Cartografo.Direction.DECRESCENTE;
    int low=Math.min(a.km(),b.km()),high=Math.max(a.km(),b.km());
    var ordered=new ArrayList<>(catalog.tolls());
    ordered.sort(direction==Cartografo.Direction.CRESCENTE
      ?Comparator.comparingInt(NationalTollCatalog.Toll::kmMeters)
      :Comparator.comparingInt(NationalTollCatalog.Toll::kmMeters).reversed());
    for(var t:ordered) {
     if(!t.road().equals(a.road())||!t.uf().equals(a.uf())||t.kmMeters()<=low||t.kmMeters()>=high
       ||located(t)||!TollSemantics.active(t)||NationalCatalogQuality.nonCharge(t)
       ||NationalCatalogQuality.freeFlow(t)||!charges(t.direction(),direction)) continue;
     result.putIfAbsent(t.id(),new Lead(t,direction,a.km(),b.km()));
    }
   }
  }
  return List.copyOf(result.values());
 }
}
