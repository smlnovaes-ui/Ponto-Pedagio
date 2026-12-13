package br.com.pontopedagio.core;
import java.util.*;
/** Determine increasing/decreasing kilometre direction only from independent official anchors. */
public final class RoadDirection{
 private RoadDirection(){}
 public record Anchor(String road,String uf,int kmMeters,double routeMeters,String source){
  public Anchor{road=NationalPlazaCatalog.normalizeRoad(road);if(!uf.matches("[A-Z]{2}")||kmMeters<0||!Double.isFinite(routeMeters)||routeMeters<0||source.isBlank())throw new IllegalArgumentException("Marco inválido");}
 }
 public static Optional<Cartografo.Direction> infer(String road,String uf,double at,List<Anchor> anchors){
  if(!Double.isFinite(at)||at<0)return Optional.empty();String normalized=NationalPlazaCatalog.normalizeRoad(road);
  var sorted=anchors.stream().filter(a->a.road().equals(normalized)&&a.uf().equals(uf)).sorted(Comparator.comparingDouble(Anchor::routeMeters)).toList();
  Anchor before=null,after=null;for(var a:sorted){if(a.routeMeters()<at)before=a;if(a.routeMeters()>at&&after==null)after=a;}
  if(before==null||after==null||after.routeMeters()-before.routeMeters()>20000||before.kmMeters()==after.kmMeters())return Optional.empty();
  int sign=Integer.compare(after.kmMeters(),before.kmMeters());
  for(int j=1;j<sorted.size();j++){var a=sorted.get(j-1);var b=sorted.get(j);if(a.routeMeters()==b.routeMeters()||Integer.compare(b.kmMeters(),a.kmMeters())!=sign)return Optional.empty();}
  return Optional.of(sign>0?Cartografo.Direction.CRESCENTE:Cartografo.Direction.DECRESCENTE);
 }
}
