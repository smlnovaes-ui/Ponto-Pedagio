package br.com.pontopedagio.core;
import java.time.*;
import java.util.*;
import static br.com.pontopedagio.core.Cartografo.Direction.*;
public class MoreiraDirectionTest{
 static int n;
 static void check(boolean ok){if(!ok)throw new AssertionError(n);n++;}
 static void reject(Runnable r){try{r.run();throw new AssertionError("aceitou evidência inválida");}catch(IllegalArgumentException e){n++;}}
 static NationalPlazaCatalog.Plaza plaza(String name,String direction,String lon,int km){
  return new NationalPlazaCatalog.Plaza("RioSP",name,"BR-116","SP",km,"Pindamonhangaba","Principal",direction,NationalPlazaCatalog.Status.ACTIVE,null,2026,"-22.930",lon,Instant.EPOCH);
 }
 static RouteCorridor.Candidate hit(NationalPlazaCatalog.Plaza p,boolean repeat){return new RouteCorridor.Candidate(p,35000,20,repeat,true);}
 public static void main(String[] args){
  // Synthetic coordinates: tests of logic only, not ANTT observations.
  var a=hit(plaza("Moreira César Sul","Crescente","-45.360",87000),false);
  var b=hit(plaza("Moreira César Norte","Decrescente","-45.361",86900),false);
  check(MoreiraRoundTrip.directionalTarget(List.of(a,b),CRESCENTE).lon()==-45.360);
  check(MoreiraRoundTrip.directionalTarget(List.of(a,b),DECRESCENTE).lon()==-45.361);
  check(MoreiraRoundTrip.directionalTarget(List.of(a,a,b),CRESCENTE).lon()==-45.360);
  check(MoreiraRoundTrip.directionalTarget(List.of(b),DECRESCENTE).lon()==-45.361);
  reject(()->MoreiraRoundTrip.directionalTarget(List.of(b),CRESCENTE));
  reject(()->MoreiraRoundTrip.directionalTarget(List.of(a,hit(a.plaza(),true)),CRESCENTE));
  reject(()->MoreiraRoundTrip.directionalTarget(List.of(a,hit(plaza("Outra praça","Crescente","-45.360",87000),false)),CRESCENTE));
  reject(()->MoreiraRoundTrip.directionalTarget(List.of(a,hit(plaza("Moreira César Norte","Decrescente","-45.370",87000),false)),CRESCENTE));
  reject(()->MoreiraRoundTrip.directionalTarget(List.of(a,hit(plaza("Moreira César Sul","Crescente","-45.3601",87000),false)),CRESCENTE));
  var x=new GeoRouteMatcher.Coordinate(-22.930,-45.360);var y=new GeoRouteMatcher.Coordinate(-22.931,-45.362);
  check(MoreiraRoundTrip.matchesDirection(x,y,true));check(MoreiraRoundTrip.matchesDirection(y,x,false));
  check(!MoreiraRoundTrip.matchesDirection(x,y,false));check(!MoreiraRoundTrip.matchesDirection(x,x,true));
  System.out.println(n+" verificações P06 de identidade/sentido (fixture) aprovadas");
 }
}
