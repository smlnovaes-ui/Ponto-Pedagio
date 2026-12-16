package br.com.pontopedagio.core;

import java.util.*;
import java.time.*;
/** Finds geographically plausible plazas without assuming that road name, direction or charging is confirmed. */
public final class RouteCorridor {
 private RouteCorridor(){}
 public record Candidate(NationalPlazaCatalog.Plaza plaza,double distanceAlong,double offset,boolean repeated,boolean historicalPending){}
 public static List<Candidate> discover(OpenRouting.Geometry geometry,NationalPlazaCatalog.Catalog catalog,LocalDate day,double tolerance){
  Objects.requireNonNull(day);
  if(!Double.isFinite(tolerance)||tolerance<=0||tolerance>150||catalog.plazas().size()>20000||(long)catalog.plazas().size()*geometry.points().size()>20000000)throw new IllegalArgumentException("Limite de pesquisa");
  var out=new ArrayList<Candidate>();var points=geometry.points();
  for(var p:catalog.plazas()){
   var coordinate=GeoRouteMatcher.coordinate(p);if(coordinate.isEmpty())continue;
   if(p.deactivation()!=null&&!day.isBefore(p.deactivation()))continue;
   double cumulative=0,best=Double.POSITIVE_INFINITY,along=0,first=Double.NaN;boolean repeated=false;
   for(int j=1;j<points.size();j++){
    var a=points.get(j-1);var b=points.get(j);double dx=GeoRouteMatcher.x(a,b),dy=GeoRouteMatcher.y(a,b),len=Math.hypot(dx,dy);
    if(len>0&&len<=10000){
     double x=GeoRouteMatcher.x(a,coordinate.get()),y=GeoRouteMatcher.y(a,coordinate.get());
     double t=Math.max(0,Math.min(1,(x*dx+y*dy)/(len*len))),off=Math.hypot(x-t*dx,y-t*dy),pos=cumulative+t*len;
     if(off<=tolerance){if(Double.isNaN(first))first=pos;else if(pos-first>2*tolerance)repeated=true;if(off<best){best=off;along=pos;}}
    }
    cumulative+=len;
   }
   if(Double.isFinite(best))out.add(new Candidate(p,along,best,repeated,true));
  }
  out.sort(Comparator.comparingDouble(Candidate::distanceAlong));return List.copyOf(out);
 }

 /**
  * Promotes corridor candidates to physical toll points only when the route
  * contains road-step evidence. It filters the catalog direction inferred
  * from the ordered kilometre progression and collapses lane/free-flow rows
  * belonging to the same physical point.
  */
 public static List<Candidate> discoverPhysical(OpenRouting.Geometry geometry,NationalPlazaCatalog.Catalog catalog,LocalDate day,double tolerance){
  Objects.requireNonNull(geometry);if(geometry.roads().isEmpty())return List.of();
  var candidates=discover(geometry,catalog,day,tolerance).stream().filter(c->geometry.roads().contains(c.plaza().road())).toList();
  if(candidates.isEmpty())return List.of();
  var sites=new LinkedHashMap<String,List<Candidate>>();
  for(var c:candidates)sites.computeIfAbsent(siteKey(c.plaza()),ignored->new ArrayList<>()).add(c);
  var ordered=new ArrayList<>(sites.values());ordered.sort(Comparator.comparingDouble(g->g.stream().mapToDouble(Candidate::distanceAlong).min().orElse(Double.POSITIVE_INFINITY)));
  var expected=new HashMap<String,Cartografo.Direction>();
  for(var road:ordered.stream().flatMap(Collection::stream).map(c->c.plaza().road()+"|"+c.plaza().uf()).distinct().toList()){
   var km=ordered.stream().filter(g->g.stream().anyMatch(c->(c.plaza().road()+"|"+c.plaza().uf()).equals(road))).map(g->g.get(0).plaza().kmMeters()).toList();
   int trend=0;for(int i=1;i<km.size();i++){int d=Integer.compare(km.get(i),km.get(i-1));if(d==0)continue;if(trend==0)trend=d;else if(trend!=d){trend=0;break;}}
   if(trend!=0)expected.put(road,trend>0?Cartografo.Direction.CRESCENTE:Cartografo.Direction.DECRESCENTE);
  }
  var result=new ArrayList<Candidate>();
  for(var group:ordered){
   var first=group.get(0);var routeDirection=expected.get(first.plaza().road()+"|"+first.plaza().uf());
   if(routeDirection==null)continue;
   var valid=group.stream().filter(c->charges(c.plaza().direction(),routeDirection)).sorted(Comparator.comparingDouble(Candidate::offset)).toList();
   if(!valid.isEmpty())result.add(valid.get(0));
  }
  result.sort(Comparator.comparingDouble(Candidate::distanceAlong));return List.copyOf(result);
 }

 private static boolean charges(String raw,Cartografo.Direction direction){
  String value=NationalPlazaCatalog.norm(raw);boolean both=value.contains("crescente")&&value.contains("decrescente");
  return both||value.equals(direction==Cartografo.Direction.CRESCENTE?"crescente":"decrescente");
 }

 private static String siteKey(NationalPlazaCatalog.Plaza p){
  try{
   double lat=Double.parseDouble(p.latitude().replace(',','.')),lon=Double.parseDouble(p.longitude().replace(',','.'));
   return p.road()+"|"+p.uf()+"|"+p.kmMeters()+"|"+String.format(Locale.ROOT,"%.5f|%.5f",lat,lon);
  }catch(RuntimeException e){return p.road()+"|"+p.uf()+"|"+p.kmMeters()+"|"+NationalPlazaCatalog.norm(p.name());}
 }
}
