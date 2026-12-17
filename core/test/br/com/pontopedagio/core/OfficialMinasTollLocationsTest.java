package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

public class OfficialMinasTollLocationsTest {
 static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
 static NationalTollCatalog.Toll toll(String id,int km){
  return new NationalTollCatalog.Toll(id,id,"MOTIVA MINAS SP","BR-381","MG","",km,"","","ANTT","Bidirecional",
   "Praça física","Ativo",Map.of("categoria_1",new BigDecimal("3.70")),LocalDate.of(2026,5,12),null,
   NationalTollCatalog.SourceKind.OFFICIAL_OPERATOR,"https://fonte",Instant.EPOCH);
 }
 static GeoRouteMatcher.Coordinate point(String lat,String lon){
  return new GeoRouteMatcher.Coordinate(Double.parseDouble(lat),Double.parseDouble(lon));
 }
 public static void main(String[] args){
  var original=new NationalTollCatalog.Catalog(List.of(toll("fernao-p5",735500),toll("fernao-p6",658300)),Instant.EPOCH,0,Set.of("MG"));
  var catalog=OfficialMinasTollLocations.apply(original);
  var a=catalog.tolls().get(0);var b=catalog.tolls().get(1);
  check(a.sourceUrl().equals(original.tolls().get(0).sourceUrl()),"fonte da tarifa preservada");
  check(NationalTollCatalog.encode(catalog).equals(NationalTollCatalog.encode(OfficialMinasTollLocations.apply(catalog))),"aplicação idempotente");
  var p=point(a.latitude(),a.longitude());var q=point(b.latitude(),b.longitude());
  var line=new ArrayList<GeoRouteMatcher.Coordinate>();
  for(int i=0;i<=100;i++){double f=i/100d;line.add(new GeoRouteMatcher.Coordinate(p.lat()+(q.lat()-p.lat())*f,p.lon()+(q.lon()-p.lon())*f));}
  var steps=List.of(new RouteRoadHints.Step(Set.of("BR-262"),"rótulo anterior",line,3600),
   new RouteRoadHints.Step(Set.of("BR-381"),"Fernão Dias",List.of(q),1));
  var route=new OpenRouting.Geometry(line,100000,3600,steps);
  check(OfficialMinasTollLocations.corroboratedStep(route,a),"dois pontos oficiais e rodovia adjacente");
  check(TollRouteSimulator.hasLocalRoadEvidence(route,new TollRouteSimulator.Passage(a,0,1)),"evidência corroborada");
  var isolated=new OpenRouting.Geometry(line,100000,3600,List.of(steps.get(0)));
  check(!OfficialMinasTollLocations.corroboratedStep(isolated,a),"sem rodovia adjacente");
  var single=new OpenRouting.Geometry(List.of(p,q),100000,3600,List.of(
   new RouteRoadHints.Step(Set.of("BR-262"),"",List.of(p,p),60),steps.get(1)));
  check(!OfficialMinasTollLocations.corroboratedStep(single,a),"ponto isolado não confirma rodovia");
  var wrong=new NationalTollCatalog.Toll(a.id(),a.name(),a.concession(),a.road(),a.uf(),a.municipality(),a.kmMeters(),
   "-21.5","-45.2",a.regulator(),a.direction(),a.type(),a.status(),a.tariffs(),a.validFrom(),a.validTo(),a.sourceKind(),a.sourceUrl(),a.retrievedAt());
  check(!OfficialMinasTollLocations.corroboratedStep(route,wrong),"coordenadas divergentes");
  check(Nova381Locations.find(a).isEmpty(),"concessões distintas");
  var unknown=new OpenRouting.Geometry(List.of(p,q),100000,3600,List.of());
  String pending=RouteTollPlanner.describeRoundTrip("A","B",route,unknown,catalog,LocalDate.of(2026,12,17));
  check(pending.contains("total pendente de conferência")&&!pending.contains("Total calculado ida e volta"),"retorno incompleto bloqueia total");
  System.out.println("Evidência geográfica de Minas aprovada");
 }
}
