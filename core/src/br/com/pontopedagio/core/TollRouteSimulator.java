package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

/**
 * Simulates a route strictly from a Ponto Rota catalog already held locally.
 * It reports Free Flow candidates separately because their charge depends on
 * the actual entry/exit path and must not be added as a fixed plaza tariff.
 */
public final class TollRouteSimulator {
 private TollRouteSimulator(){}

 public record Passage(NationalTollCatalog.Toll toll,double distanceAlong,double offset){
  public Passage{Objects.requireNonNull(toll);if(!Double.isFinite(distanceAlong)||!Double.isFinite(offset)||distanceAlong<0||offset<0)throw new IllegalArgumentException("passagem inválida");}
 }
 public record Simulation(List<Passage> physical,List<Passage> freeFlow,BigDecimal physicalTotal,int physicalWithoutCarTariff){
  public Simulation{
   physical=List.copyOf(physical);freeFlow=List.copyOf(freeFlow);Objects.requireNonNull(physicalTotal);
   if(physicalWithoutCarTariff<0)throw new IllegalArgumentException("tarifas ausentes inválidas");
  }
 }

 public static Simulation simulate(OpenRouting.Geometry geometry,NationalTollCatalog.Catalog catalog,LocalDate day){
  return simulate(geometry,catalog,day,150d);
 }
 public static Simulation simulate(OpenRouting.Geometry geometry,NationalTollCatalog.Catalog catalog,LocalDate day,double baseTolerance){
  Objects.requireNonNull(geometry);Objects.requireNonNull(catalog);Objects.requireNonNull(day);
  var byPlaza=new HashMap<String,NationalTollCatalog.Toll>();
  for(var toll:catalog.tolls())byPlaza.putIfAbsent(key(toll.name(),toll.road(),toll.uf(),toll.kmMeters()),toll);

  var physical=new ArrayList<Passage>();var freeFlow=new ArrayList<Passage>();var seen=new HashSet<String>();
  BigDecimal total=BigDecimal.ZERO;int missing=0;
  var plazas=NationalTollCatalog.toPlazaCatalog(catalog);
  for(var candidate:RouteCorridor.discoverPhysical(geometry,plazas,day,baseTolerance)){
   var plaza=candidate.plaza();var toll=byPlaza.get(key(plaza.name(),plaza.road(),plaza.uf(),plaza.kmMeters()));
   if(toll==null||!seen.add(toll.id()))continue;
   var passage=new Passage(toll,candidate.distanceAlong(),candidate.offset());
   if(isFreeFlow(toll)){freeFlow.add(passage);continue;}
   physical.add(passage);
   BigDecimal tariff=toll.carTariff();
   if(tariff==null)missing++;else total=total.add(tariff);
  }
  return new Simulation(physical,freeFlow,total,missing);
 }

 private static boolean isFreeFlow(NationalTollCatalog.Toll toll){return NationalPlazaCatalog.norm(toll.type()).equals("free_flow");}
 private static String key(String name,String road,String uf,int km){
  return NationalPlazaCatalog.norm(name)+"|"+road+"|"+uf+"|"+km;
 }
}
