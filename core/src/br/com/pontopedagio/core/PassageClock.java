package br.com.pontopedagio.core;

import java.time.*;
import java.util.*;

/** Estimates a local passage time from the routing steps. Ambiguous projections remain unknown. */
public final class PassageClock {
 private PassageClock() {}
 public static Optional<LocalDateTime> estimate(OpenRouting.Geometry geometry,TollRouteSimulator.Passage passage,
                                                  LocalDateTime departure){
  if(departure==null)return Optional.empty();
  var toll=passage.toll();
  try {
   var target=new GeoRouteMatcher.Coordinate(Double.parseDouble(toll.latitude().replace(',','.')),
    Double.parseDouble(toll.longitude().replace(',','.')));
   double elapsed=0,best=Double.POSITIVE_INFINITY,bestTime=0;
   boolean ambiguous=false;
   for(var step:geometry.steps()){
    var points=step.geometry();double length=0;
    for(int i=1;i<points.size();i++)length+=distance(points.get(i-1),points.get(i));
    double walked=0;
    for(int i=1;i<points.size();i++){
     var a=points.get(i-1);var b=points.get(i);
     double dx=GeoRouteMatcher.x(a,b),dy=GeoRouteMatcher.y(a,b),len=Math.hypot(dx,dy);
     if(len>0&&len<=10000&&length>0&&step.roads().contains(toll.road())){
      double x=GeoRouteMatcher.x(a,target),y=GeoRouteMatcher.y(a,target);
      double u=Math.max(0,Math.min(1,(x*dx+y*dy)/(len*len)));
      double offset=Math.hypot(x-u*dx,y-u*dy),time=elapsed+step.seconds()*(walked+u*len)/length;
      if(offset<best-1){best=offset;bestTime=time;ambiguous=false;}
      else if(Math.abs(offset-best)<=1&&Math.abs(time-bestTime)>60)ambiguous=true;
     }
     walked+=len;
    }
    elapsed+=step.seconds();
   }
   if(best>150||ambiguous||!Double.isFinite(bestTime))return Optional.empty();
   return Optional.of(departure.plusSeconds(Math.round(bestTime)));
  }catch(RuntimeException ex){return Optional.empty();}
 }
 private static double distance(GeoRouteMatcher.Coordinate a,GeoRouteMatcher.Coordinate b){
  return Math.hypot(GeoRouteMatcher.x(a,b),GeoRouteMatcher.y(a,b));
 }
}
