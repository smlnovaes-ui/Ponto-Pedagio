package br.com.pontopedagio.core;

import java.util.*;

/** Research order only. All states remain eligible for routing and monitoring. */
public final class CoveragePriority {
 private CoveragePriority(){}
 public static final List<String> PRIMARY=List.of("SP","RJ","MG");
 public static boolean primary(String uf){return PRIMARY.contains(uf);}
 public record Rank(int tier,double distanceKm) implements Comparable<Rank>{
  @Override public int compareTo(Rank other){
   int c=Integer.compare(tier,other.tier);
   return c!=0?c:Double.compare(distanceKm,other.distanceKm);
  }
 }
 public static Rank rank(NationalTollCatalog.Toll toll){
  double distance=Double.POSITIVE_INFINITY;
  try{
   double lat=Double.parseDouble(toll.latitude().replace(',','.'));
   double lon=Double.parseDouble(toll.longitude().replace(',','.'));
   if(Double.isFinite(lat)&&Double.isFinite(lon)&&Math.abs(lat)<=90&&Math.abs(lon)<=180){
    double a=Math.pow(Math.sin(Math.toRadians(lat-NationalCoverageAudit.LORENA_LAT)/2),2)
     +Math.cos(Math.toRadians(lat))*Math.cos(Math.toRadians(NationalCoverageAudit.LORENA_LAT))
     *Math.pow(Math.sin(Math.toRadians(lon-NationalCoverageAudit.LORENA_LON)/2),2);
    distance=12742.0176*Math.asin(Math.min(1,Math.sqrt(a)));
   }
  }catch(RuntimeException ignored){}
  int tier=primary(toll.uf())?0:distance<=NationalCoverageAudit.RADIUS_KM?1:2;
  return new Rank(tier,distance);
 }
}
