package br.com.pontopedagio.core;

import java.util.*;
import java.time.*;
/** Finds geographically plausible plazas without assuming that road name, direction or charging is confirmed. */
public final class RouteCorridor {
 private RouteCorridor(){}
 public record Candidate(NationalPlazaCatalog.Plaza plaza,double distanceAlong,double offset,boolean repeated,boolean historicalPending){}
 public static List<Candidate> discover(OpenRouting.Geometry geometry,NationalPlazaCatalog.Catalog catalog,LocalDate day,double tolerance){
  Objects.requireNonNull(day);
  Objects.requireNonNull(catalog);Objects.requireNonNull(geometry);
  // Do not let a federal-only export erase a state-concession route. The
  // regional rows are merged and deduplicated before the spatial scan.
  catalog=RegionalPlazaCatalog.merge(catalog);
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
}
