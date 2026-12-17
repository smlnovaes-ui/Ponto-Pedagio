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
     double allowed=effectiveTolerance(p,coordinate.get(),tolerance);
     if(off<=allowed){if(Double.isNaN(first))first=pos;else if(pos-first>2*allowed)repeated=true;if(off<best){best=off;along=pos;}}
    }
    cumulative+=len;
   }
   if(Double.isFinite(best))out.add(new Candidate(p,along,best,repeated,true));
  }
  out.sort(Comparator.comparingDouble(Candidate::distanceAlong));return List.copyOf(out);
 }

 /**
  * Allows for the precision actually published in the national source. ANTT
  * contains valid coordinates rounded to one or two decimal places; for those
  * rows, the road and direction checks below remain mandatory.
  */
 private static double effectiveTolerance(NationalPlazaCatalog.Plaza plaza,GeoRouteMatcher.Coordinate coordinate,double base){
  double latitude=coordinateResolution(plaza.latitude(),true,coordinate.lat());
  double longitude=coordinateResolution(plaza.longitude(),false,coordinate.lat());
  double published=Math.hypot(latitude,longitude);
  return Math.max(base,Math.min(12_000d,published));
 }
 private static double coordinateResolution(String raw,boolean latitude,double latitudeAtPoint){
  if(raw==null)return 0d;
  String value=raw.strip().replace(',','.');int point=value.indexOf('.');
  if(point<0)return 0d;
  int decimals=0;
  for(int i=point+1;i<value.length()&&Character.isDigit(value.charAt(i));i++)decimals++;
  if(decimals==0)return 0d;
  double meters=111_195d*Math.pow(10d,-decimals);
  if(!latitude)meters*=Math.max(.15d,Math.abs(Math.cos(Math.toRadians(latitudeAtPoint))));
  return meters;
 }

 /**
  * Promotes corridor candidates to physical toll points only when the route
  * contains road-step evidence. It filters the catalog direction inferred
  * from the ordered kilometre progression and collapses lane/free-flow rows
  * belonging to the same physical point.
  */
 public static List<Candidate> discoverPhysical(OpenRouting.Geometry geometry,NationalPlazaCatalog.Catalog catalog,LocalDate day,double tolerance){
  Objects.requireNonNull(geometry);if(geometry.roads().isEmpty())return List.of();
  var candidates=discover(geometry,catalog,day,tolerance).stream()
   .filter(c->c.plaza().status()==NationalPlazaCatalog.Status.ACTIVE)
   .filter(c->geometry.roads().contains(c.plaza().road())).toList();
  if(candidates.isEmpty())return List.of();
  var sites=new LinkedHashMap<String,List<Candidate>>();
  for(var c:candidates)sites.computeIfAbsent(siteKey(c.plaza()),ignored->new ArrayList<>()).add(c);
  var ordered=new ArrayList<>(sites.values());ordered.sort(Comparator.comparingDouble(g->g.stream().mapToDouble(Candidate::distanceAlong).min().orElse(Double.POSITIVE_INFINITY)));
  var expected=new HashMap<String,Cartografo.Direction>();
  for(var road:ordered.stream().flatMap(Collection::stream).map(c->c.plaza().road()+"|"+c.plaza().uf()).distinct().toList()){
   var km=ordered.stream().filter(g->g.stream().anyMatch(c->(c.plaza().road()+"|"+c.plaza().uf()).equals(road))).map(g->g.get(0).plaza().kmMeters()).toList();
   int trend=0;for(int i=1;i<km.size();i++){int d=Integer.compare(km.get(i),km.get(i-1));if(d==0)continue;if(trend==0)trend=d;else if(trend!=d){trend=0;break;}}
   if(trend==0){
    for(var group:ordered){
     var sample=group.get(0).plaza();if(!(sample.road()+"|"+sample.uf()).equals(road))continue;
     var inferred=inferDirectionFromCatalog(geometry,sample,catalog);if(inferred.isPresent()){trend=inferred.get()==Cartografo.Direction.CRESCENTE?1:-1;break;}
    }
   }
   if(trend!=0)expected.put(road,trend>0?Cartografo.Direction.CRESCENTE:Cartografo.Direction.DECRESCENTE);
  }
  var result=new ArrayList<Candidate>();
  for(var group:ordered){
   var first=group.get(0);var routeDirection=expected.get(first.plaza().road()+"|"+first.plaza().uf());
   var valid=group.stream().filter(c->charges(c.plaza().direction(),routeDirection)).sorted(Comparator.comparingDouble(Candidate::offset)).toList();
   if(!valid.isEmpty())result.add(valid.get(0));
  }
  result.sort(Comparator.comparingDouble(Candidate::distanceAlong));return List.copyOf(result);
 }

 private static boolean charges(String raw,Cartografo.Direction direction){
  String value=NationalPlazaCatalog.norm(raw).replace('_',' ').replaceAll("\\s+"," ").strip();
  // "Bidirecional" can describe the tariff system with collection on one leg.
  // Require an explicit charging direction before counting the passage.
  boolean both=Set.of("ambos","both","dois sentidos","crescente decrescente","decrescente crescente","crescente e decrescente","decrescente e crescente").contains(value);
  return both||(direction!=null&&value.equals(direction==Cartografo.Direction.CRESCENTE?"crescente":"decrescente"));
 }

 private static String siteKey(NationalPlazaCatalog.Plaza p){
  try{
   double lat=Double.parseDouble(p.latitude().replace(',','.')),lon=Double.parseDouble(p.longitude().replace(',','.'));
   return p.road()+"|"+p.uf()+"|"+p.kmMeters()+"|"+String.format(Locale.ROOT,"%.5f|%.5f",lat,lon);
  }catch(RuntimeException e){return p.road()+"|"+p.uf()+"|"+p.kmMeters()+"|"+NationalPlazaCatalog.norm(p.name());}
 }

 private static Optional<Cartografo.Direction> inferDirectionFromCatalog(OpenRouting.Geometry geometry,NationalPlazaCatalog.Plaza sample,NationalPlazaCatalog.Catalog catalog){
  var base=GeoRouteMatcher.coordinate(sample);if(base.isEmpty())return Optional.empty();
  var anchors=new LinkedHashMap<String,NationalPlazaCatalog.Plaza>();
  for(var p:catalog.plazas()){
   if(!p.road().equals(sample.road())||!p.uf().equals(sample.uf())||p.status()!=NationalPlazaCatalog.Status.ACTIVE||GeoRouteMatcher.coordinate(p).isEmpty())continue;
   anchors.putIfAbsent(siteKey(p),p);
  }
  var points=new ArrayList<>(anchors.values());if(points.size()<3)return Optional.empty();
  points.sort(Comparator.comparingDouble(p->distance(base.get(),GeoRouteMatcher.coordinate(p).get())));
  double[] tangent=routeTangent(geometry,base.get());if(tangent==null)return Optional.empty();
  int limit=Math.min(12,points.size());double bestAlignment=0;int sign=0;
  for(int i=0;i<limit;i++)for(int j=i+1;j<limit;j++){
   var p=points.get(i);var q=points.get(j);if(p.kmMeters()==q.kmMeters())continue;
   var low=p.kmMeters()<q.kmMeters()?p:q;var high=low==p?q:p;
   var a=GeoRouteMatcher.coordinate(low).get();var b=GeoRouteMatcher.coordinate(high).get();double dx=GeoRouteMatcher.x(a,b),dy=GeoRouteMatcher.y(a,b),norm=Math.hypot(dx,dy),dot=tangent[0]*dx+tangent[1]*dy;
   if(norm==0||dot==0)continue;double alignment=Math.abs(dot)/(Math.hypot(tangent[0],tangent[1])*norm);
   if(alignment>bestAlignment){bestAlignment=alignment;sign=dot>0?1:-1;}
  }
  if(bestAlignment<0.35||sign==0)return Optional.empty();
  return Optional.of(sign>0?Cartografo.Direction.CRESCENTE:Cartografo.Direction.DECRESCENTE);
 }

 private static double distance(GeoRouteMatcher.Coordinate a,GeoRouteMatcher.Coordinate b){return Math.hypot(GeoRouteMatcher.x(a,b),GeoRouteMatcher.y(a,b));}

 private static double[] routeTangent(OpenRouting.Geometry geometry,GeoRouteMatcher.Coordinate target){
  double best=Double.POSITIVE_INFINITY;double[] tangent=null;var points=geometry.points();
  for(int i=1;i<points.size();i++){
   var a=points.get(i-1);var b=points.get(i);double dx=GeoRouteMatcher.x(a,b),dy=GeoRouteMatcher.y(a,b),len=Math.hypot(dx,dy);if(len==0)continue;
   double px=GeoRouteMatcher.x(a,target),py=GeoRouteMatcher.y(a,target),t=Math.max(0,Math.min(1,(px*dx+py*dy)/(len*len))),off=Math.hypot(px-t*dx,py-t*dy);
   if(off<best){best=off;tangent=new double[]{dx,dy};}
  }
  return tangent;
 }
}
