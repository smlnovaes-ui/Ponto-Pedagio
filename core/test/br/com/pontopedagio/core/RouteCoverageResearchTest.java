package br.com.pontopedagio.core;
import java.time.*;
import java.math.BigDecimal;
import java.util.*;

/** Regression for any road with unlocated official catalog entries. */
public final class RouteCoverageResearchTest {
 static final LocalDate DAY=LocalDate.of(2026,12,17);
 static void check(boolean v,String message){if(!v)throw new AssertionError(message);}
 static NationalTollCatalog.Toll toll(String id,int km,String lat,String lon,String direction,String type){
  return new NationalTollCatalog.Toll(id,id,"Operadora","BR-999","SP","Cidade",km,lat,lon,"Regulador",
   direction,type,"Ativa",Map.of("categoria_1",new BigDecimal("5.00")),DAY.minusDays(1),null,
   NationalTollCatalog.SourceKind.OFFICIAL_ANTT,"https://example.org/tarifa",Instant.parse("2026-12-17T15:00:00Z"));
 }
 static OpenRouting.Geometry geometry(List<GeoRouteMatcher.Coordinate> points,Set<String> roads){
  return new OpenRouting.Geometry(points,2200,120,List.of(new RouteRoadHints.Step(roads,"Via",points,120)));
 }
 public static void main(String[] args){
  var a=new GeoRouteMatcher.Coordinate(-23.0000,-46.0000);
  var b=new GeoRouteMatcher.Coordinate(-23.0000,-46.0100);
  var c=new GeoRouteMatcher.Coordinate(-23.0000,-46.0200);
  var catalog=new NationalTollCatalog.Catalog(List.of(
   toll("inicio",1000,"-23.0000","-46.0000","Ambos","Praça física"),
   toll("meio",2000,"","","Crescente","Praça física"),
   toll("sentido oposto",2000,"","","Decrescente","Praça física"),
   toll("pórtico",2200,"","","Ambos","Free Flow"),
   toll("fim",3000,"-23.0000","-46.0200","Ambos","Praça física"),
   toll("fora",4000,"","","Ambos","Praça física")),Instant.EPOCH,0,Set.of("SP"));
  var forward=RouteCoverageResearch.find(geometry(List.of(a,b,c),Set.of("BR-999")),catalog,DAY);
  check(forward.size()==1&&forward.get(0).toll().id().equals("meio"),"ida: sentido e intervalo");
  var reverse=RouteCoverageResearch.find(geometry(List.of(c,b,a),Set.of("BR-999")),catalog,DAY);
  check(reverse.size()==1&&reverse.get(0).toll().id().equals("sentido oposto"),"volta: sentido inverso");
  check(RouteCoverageResearch.find(geometry(List.of(a,b,c),Set.of("SP-001")),catalog,DAY).isEmpty(),"outra rodovia");
  var broken=new OpenRouting.Geometry(List.of(a,b,c),2200,120,List.of(
    new RouteRoadHints.Step(Set.of("BR-999"),"Via",List.of(a,b),60),
    new RouteRoadHints.Step(Set.of("SP-001"),"Outra",List.of(b,c),60)));
  check(RouteCoverageResearch.find(broken,catalog,DAY).isEmpty(),"trecho descontínuo");
  check(RouteCoverageResearch.find(new OpenRouting.Geometry(List.of(a,b,c),2200,120),catalog,DAY).isEmpty(),"sem passos");
  check(!TollRouteSimulator.simulateAndAssess(geometry(List.of(a,b,c),Set.of("BR-999")),catalog,DAY).readyForFixedTotal(),"indício não autoriza total");
  System.out.println("RouteCoverageResearch: 6 verificações aprovadas");
 }
}
