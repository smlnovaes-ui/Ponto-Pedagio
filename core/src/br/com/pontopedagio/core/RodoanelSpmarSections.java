package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

/** Section estimates for the documented SPMAR Leste/Sul connection. */
public final class RodoanelSpmarSections {
 private RodoanelSpmarSections(){}
 public static final LocalDate REFERENCE_EFFECTIVE_FROM=LocalDate.of(2026,7,1);
 public static final String TARIFF_SOURCE="https://do-api-publication-pdf.doe.sp.gov.br/v1/editions/aaa2e3f8-d4f3-4c2d-a681-cb59638d200b#page=58";
 public static final String RULE_SOURCE="https://www.spmar.com.br/web/spmar-passar-a-aceitar-pagamento-de-pedagio-com-cartao-por-aproximacao-nos-trechos-sul-e-leste-do-rodoanel/";
 private static final GeoRouteMatcher.Coordinate AYRTON=new GeoRouteMatcher.Coordinate(-23.45843996,-46.34420472);
 private static final GeoRouteMatcher.Coordinate ANCHIETA=new GeoRouteMatcher.Coordinate(-23.75645803,-46.54212774);
 public record Estimate(String section,BigDecimal tariff,GeoRouteMatcher.Coordinate access,String direction){}
 private static double distance(GeoRouteMatcher.Coordinate a,GeoRouteMatcher.Coordinate b){
  return Math.hypot(GeoRouteMatcher.x(a,b),GeoRouteMatcher.y(a,b));
 }
 private static Set<String> nearestRoad(List<RouteRoadHints.Step> steps,int index,int increment){
  for(int i=index;i>=0&&i<steps.size()&&Math.abs(i-index)<4;i+=increment)
   if(!steps.get(i).roads().isEmpty())return steps.get(i).roads();
  return Set.of();
 }
 /** Returns indicative section costs from the last recorded tariff. The reference has no known end date.
  * Estimates remain subject to access and tariff verification before closing a total. */
 public static List<Estimate> estimate(OpenRouting.Geometry geometry,LocalDate day){
  if(day==null||day.isBefore(REFERENCE_EFFECTIVE_FROM))return List.of();
  var steps=geometry.steps();var out=new ArrayList<Estimate>();
  for(int i=0;i<steps.size();i++){
   if(!steps.get(i).roads().contains("SP-021"))continue;
   int end=i;while(end+1<steps.size()&&steps.get(end+1).roads().contains("SP-021"))end++;
   var first=steps.get(i).geometry();var last=steps.get(end).geometry();
   if(first.isEmpty()||last.isEmpty()){i=end;continue;}
   var startPoint=first.get(0);var endPoint=last.get(last.size()-1);
   var before=nearestRoad(steps,i-1,-1);var after=nearestRoad(steps,end+1,1);
   boolean outbound=before.contains("SP-070")&&after.contains("SP-150")&&distance(startPoint,AYRTON)<3000&&distance(endPoint,ANCHIETA)<3000;
   boolean inbound=before.contains("SP-150")&&after.contains("SP-070")&&distance(startPoint,ANCHIETA)<3000&&distance(endPoint,AYRTON)<3000;
   if(outbound||inbound){
    if(outbound){out.add(new Estimate("Leste",new BigDecimal("4.30"),startPoint,"acesso Ayrton Senna"));
     out.add(new Estimate("Sul",new BigDecimal("5.70"),endPoint,"acesso Anchieta"));}
    else{out.add(new Estimate("Sul",new BigDecimal("5.70"),startPoint,"acesso Anchieta"));
     out.add(new Estimate("Leste",new BigDecimal("4.30"),endPoint,"acesso Ayrton Senna"));}
   }
   i=end;
  }
  return List.copyOf(out);
 }
}
