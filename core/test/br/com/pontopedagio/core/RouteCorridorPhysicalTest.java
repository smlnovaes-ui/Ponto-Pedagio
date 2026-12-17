package br.com.pontopedagio.core;
import java.time.*;import java.util.*;
public class RouteCorridorPhysicalTest{
 static int n;static void ok(boolean b){if(!b)throw new AssertionError(n);n++;}
 static NationalPlazaCatalog.Plaza plaza(String name,int km,String direction,String lon){
  return new NationalPlazaCatalog.Plaza("qa",name,"BR-116","SP",km,"Cidade","dupla",direction,NationalPlazaCatalog.Status.ACTIVE,null,2026,"-23",lon,Instant.EPOCH);
 }
 public static void main(String[] args){
  var a=new GeoRouteMatcher.Coordinate(-23,-46.02);var b=new GeoRouteMatcher.Coordinate(-23,-45.98);
  var forwardStep=new RouteRoadHints.Step(Set.of("BR-116"),"Rodovia BR-116",List.of(a,b),100);
  var reverseStep=new RouteRoadHints.Step(Set.of("BR-116"),"Rodovia BR-116",List.of(b,a),100);
  var forward=new OpenRouting.Geometry(List.of(a,b),4440,100,List.of(forwardStep));
  var reverse=new OpenRouting.Geometry(List.of(b,a),4440,100,List.of(reverseStep));
  var p1=plaza("P1 crescente",10000,"Crescente","-46.00000");
  var p1Reverse=plaza("P1 decrescente",10000,"Decrescente","-46.00000");
  var p2=plaza("P2 faixa 1",11000,"Crescente","-45.99000");
  var p2Duplicate=plaza("P2 faixa 2",11000,"Crescente","-45.99000");
  var p2Reverse=plaza("P2 decrescente",11000,"Decrescente","-45.99000");
  var catalog=new NationalPlazaCatalog.Catalog(List.of(p1,p1Reverse,p2,p2Duplicate,p2Reverse),0,Instant.EPOCH);
  var out=RouteCorridor.discoverPhysical(forward,catalog,LocalDate.of(2026,12,16),80);
  ok(out.size()==2);ok(out.stream().allMatch(c->NationalPlazaCatalog.norm(c.plaza().direction()).equals("crescente")));
  var back=RouteCorridor.discoverPhysical(reverse,catalog,LocalDate.of(2026,12,16),80);
  ok(back.size()==2);ok(back.stream().allMatch(c->NationalPlazaCatalog.norm(c.plaza().direction()).equals("decrescente")));
  var inactive=new NationalPlazaCatalog.Plaza("histórica","P1 antiga","BR-116","SP",10000,"Cidade","dupla","Crescente",
   NationalPlazaCatalog.Status.INACTIVE,LocalDate.of(2025,1,1),2025,"-23","-46.00000",Instant.EPOCH);
  var withInactive=new NationalPlazaCatalog.Catalog(List.of(inactive,p1,p1Reverse,p2,p2Duplicate,p2Reverse),0,Instant.EPOCH);
  var activeOnly=RouteCorridor.discoverPhysical(forward,withInactive,LocalDate.of(2026,12,16),80);
  ok(activeOnly.size()==2);ok(activeOnly.stream().allMatch(c->c.plaza().status()==NationalPlazaCatalog.Status.ACTIVE));
  var anchorLow=plaza("Âncora baixa",9000,"Crescente","-46.03000");
  var anchorHigh=plaza("Âncora alta",12000,"Crescente","-45.97000");
  var single=new NationalPlazaCatalog.Catalog(List.of(p1,p1Reverse,anchorLow,anchorHigh),0,Instant.EPOCH);
  ok(RouteCorridor.discoverPhysical(forward,single,LocalDate.of(2026,12,16),80).size()==1);
  ok(RouteCorridor.discoverPhysical(reverse,single,LocalDate.of(2026,12,16),80).stream().allMatch(c->NationalPlazaCatalog.norm(c.plaza().direction()).equals("decrescente")));
  var both=plaza("P1 ambos",10000,"Ambos","-46.00000");
  var one=new NationalPlazaCatalog.Catalog(List.of(both),0,Instant.EPOCH);
  ok(RouteCorridor.discoverPhysical(forward,one,LocalDate.of(2026,12,16),80).size()==1);
  ok(RouteCorridor.discoverPhysical(reverse,one,LocalDate.of(2026,12,16),80).size()==1);
  var ambiguous=new NationalPlazaCatalog.Catalog(List.of(plaza("Sistema",10000,"Bidirecional","-46.00000")),0,Instant.EPOCH);
  ok(RouteCorridor.discoverPhysical(forward,ambiguous,LocalDate.of(2026,12,16),80).isEmpty());
  System.out.println(n+" verificações de sentido e deduplicação física aprovadas");
 }
}
