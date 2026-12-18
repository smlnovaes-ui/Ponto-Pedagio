package br.com.pontopedagio.core;
import java.time.*;
import java.math.BigDecimal;
import java.util.*;

public final class RodoanelSpmarSectionsTest {
 static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
 static OpenRouting.Geometry route(boolean reverse){
  var a=new GeoRouteMatcher.Coordinate(-23.45843996,-46.34420472);
  var b=new GeoRouteMatcher.Coordinate(-23.75645803,-46.54212774);
  var start=new GeoRouteMatcher.Coordinate(-23.45,-46.34);
  var end=new GeoRouteMatcher.Coordinate(-23.76,-46.55);
  var x=reverse?b:a;var y=reverse?a:b;
  var first=reverse?end:start;var last=reverse?start:end;
  return new OpenRouting.Geometry(List.of(first,x,y,last),50000,1800,List.of(
   new RouteRoadHints.Step(Set.of(reverse?"SP-150":"SP-070"),"Entrada",List.of(first,x),60),
   new RouteRoadHints.Step(Set.of("SP-021"),"Rodoanel",List.of(x,y),1680),
   new RouteRoadHints.Step(Set.of(reverse?"SP-070":"SP-150"),"Saída",List.of(y,last),60)));
 }
 public static void main(String[] args){
  var catalog=new NationalTollCatalog.Catalog(List.of(),Instant.EPOCH,0,Set.of());
  for(boolean reverse:List.of(false,true)){
   var g=route(reverse);
   check(RodoanelSpmarSections.estimate(g,LocalDate.of(2026,6,30)).isEmpty(),"antes da vigência");
   for(var day:List.of(LocalDate.of(2026,7,1),LocalDate.of(2026,12,17),LocalDate.of(2026,12,18),LocalDate.of(2027,1,1))){
    var estimates=RodoanelSpmarSections.estimate(g,day);
    check(estimates.size()==2,"dois trechos em "+day);
    check(estimates.stream().map(RodoanelSpmarSections.Estimate::tariff).reduce(BigDecimal.ZERO,BigDecimal::add).compareTo(new BigDecimal("10.00"))==0,"subtotal indicativo");
    var assessment=TollRouteSimulator.simulateAndAssess(g,catalog,day);
    check(!assessment.readyForFixedTotal()&&assessment.blockers().stream().anyMatch(b->b.contains("Rodoanel")),"estimativa exige confirmação");
   }
  }
  System.out.println("Rodoanel SPMAR: estimativas por sentido e vigência aprovadas");
 }
}
