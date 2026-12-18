package br.com.pontopedagio.core;

import java.math.*;
import java.time.*;
import java.util.*;

public class OfficialDutraFreeFlowTest {
 static int checks;
 static void check(boolean b){if(!b)throw new AssertionError("Verificação "+checks);checks++;}
 static void price(String expected,OfficialDutraFreeFlow.Segment segment,String time,OfficialDutraFreeFlow.DayType type){
  check(OfficialDutraFreeFlow.publishedPrice(segment,LocalDateTime.parse(time),type).orElseThrow()
   .compareTo(new BigDecimal(expected))==0);
 }
 static OpenRouting.Geometry geometry(){
  var points=List.of(new GeoRouteMatcher.Coordinate(-23.4,-46.401),new GeoRouteMatcher.Coordinate(-23.4,-46.399));
  return new OpenRouting.Geometry(points,300,30,List.of(new RouteRoadHints.Step(Set.of("BR-116"),"BR-116",points,30)));
 }
 static NationalTollCatalog.Toll portal(String direction){
  return new NationalTollCatalog.Toll("portal","Pórtico Free Flow","RioSP","BR-116","SP","Guarulhos",219000,
   "-23.40000","-46.40000","ANTT",direction,"Free Flow","Ativa",Map.of(),null,null,
   NationalTollCatalog.SourceKind.OFFICIAL_ANTT,OfficialFreeFlowCatalog.SOURCE_URL,Instant.parse("2026-12-17T12:00:00Z"));
 }
 public static void main(String[] args){
  var util=OfficialDutraFreeFlow.DayType.UTIL;
  var sat=OfficialDutraFreeFlow.DayType.SABADO;var holiday=OfficialDutraFreeFlow.DayType.IDA_FERIADO;
  price("11.115732",OfficialDutraFreeFlow.Segment.SP2,"2026-12-18T08:00",util);
  price("1.852622",OfficialDutraFreeFlow.Segment.SP2,"2026-12-19T08:00",sat);
  price("5.557866",OfficialDutraFreeFlow.Segment.SP2,"2026-12-24T08:00",holiday);
  check(OfficialDutraFreeFlow.publishedPrice(OfficialDutraFreeFlow.Segment.SP2,LocalDateTime.parse("2026-12-19T08:00"),util).isEmpty());
  check(OfficialDutraFreeFlow.publishedPrice(OfficialDutraFreeFlow.Segment.SP2,LocalDateTime.parse("2026-10-22T08:00"),util).isEmpty());
  check(OfficialDutraFreeFlow.publishedPrice(OfficialDutraFreeFlow.Segment.RJ4,LocalDateTime.parse("2026-12-18T21:00"),util).isEmpty());
  var g=geometry();var catalog=new NationalTollCatalog.Catalog(List.of(portal("Crescente")),Instant.EPOCH,0,Set.of("SP"));
  var t=new OfficialDutraFreeFlow.Traversal(OfficialDutraFreeFlow.Segment.SP2,LocalDateTime.parse("2026-12-18T08:00"),util,true);
  var sim=TollRouteSimulator.simulate(g,catalog,LocalDate.parse("2026-12-18"),150,null,List.of(t));
  check(sim.freeFlow().size()==1);check(sim.freeFlowWithoutFixedRule()==0);
  check(sim.fixedFreeFlowTotal().compareTo(new BigDecimal("11.12"))==0);
  check(TollRouteSimulator.assess(g,sim,catalog,LocalDate.parse("2026-12-18")).readyForFixedTotal());
  var noPlan=TollRouteSimulator.simulate(g,catalog,LocalDate.parse("2026-12-18"));
  check(noPlan.freeFlowWithoutFixedRule()==1&&noPlan.fixedFreeFlowTotal().signum()==0);
  var reverse=new OfficialDutraFreeFlow.Traversal(OfficialDutraFreeFlow.Segment.RJ2,LocalDateTime.parse("2026-12-18T08:00"),util,true);
  var r=OfficialDutraFreeFlow.calculate(g,List.of(reverse));
  check(!OfficialDutraFreeFlow.covered(portal("Crescente"),r));
  check(OfficialDutraFreeFlow.covered(portal("Decrescente"),r));
  var partial=new OfficialDutraFreeFlow.Traversal(t.segment(),t.enteredAt(),util,true,216000,220000);
  var partialResult=OfficialDutraFreeFlow.calculate(g,List.of(partial));
  check(partialResult.total().signum()==0&&!partialResult.blockers().isEmpty()&&!partialResult.charges().get(0).confirmed());
  check(!OfficialDutraFreeFlow.calculate(g,List.of(t,t)).blockers().isEmpty());
  check(!OfficialDutraFreeFlow.calculate(g,List.of(t),t.enteredAt().plusMinutes(1)).blockers().isEmpty());
  check(!OfficialDutraFreeFlow.calculate(g,List.of(new OfficialDutraFreeFlow.Traversal(t.segment(),t.enteredAt(),util,false))).blockers().isEmpty());
  var parsedPartial=FlowRouteOptions.parse("2026-12-18T07:00","SP2@2026-12-18T08:00@UTIL@216000@220000",true).traversals().get(0);
  check(parsedPartial.valid()&&!parsedPartial.full()&&parsedPartial.entryMeters()==216000);
  try{FlowRouteOptions.parse("","SP2@2026-12-18T08:00@UTIL@220000@216000",true);throw new AssertionError();}catch(IllegalArgumentException expected){checks++;}
  check(FlowRouteOptions.parse("2026-12-18T07:00","SP2@2026-12-18T08:00@UTIL",true).traversals().size()==1);
  try{FlowRouteOptions.parse("","SP2@2026-12-18T08:00@UTIL",false);throw new AssertionError();}catch(IllegalArgumentException expected){checks++;}
  check(PassageClock.estimate(g,new TollRouteSimulator.Passage(portal("Crescente"),100,0),
   LocalDateTime.parse("2026-12-18T08:00")).orElseThrow().equals(LocalDateTime.parse("2026-12-18T08:00:15")));
  var rio=new NationalTollCatalog.Toll("rio","Free Flow Itaguaí","RioSP","BR-101","RJ","Itaguaí",414900,
   "-22.90000","-43.80000","ANTT","Crescente e Decrescente","Free Flow","Ativa",
   Map.of("categoria_1",new BigDecimal("4.90"),"riosp_fim_feriado",new BigDecimal("8.10")),
   LocalDate.of(2026,9,1),null,NationalTollCatalog.SourceKind.OFFICIAL_OPERATOR,
   OfficialRioSantosFreeFlow.TARIFF_SOURCE,Instant.parse("2026-12-17T12:00:00Z"));
  var points=List.of(new GeoRouteMatcher.Coordinate(-22.90000,-43.801),new GeoRouteMatcher.Coordinate(-22.90000,-43.799));
  var rioRoute=new OpenRouting.Geometry(points,210,60,List.of(new RouteRoadHints.Step(Set.of("BR-101"),"BR-101",points,60)));
  var rioCatalog=new NationalTollCatalog.Catalog(List.of(rio),Instant.EPOCH,0,Set.of("RJ"));
  var before=TollRouteSimulator.simulate(rioRoute,rioCatalog,LocalDate.of(2026,12,18),150,LocalDateTime.parse("2026-12-18T17:58:00"),List.of());
  var after=TollRouteSimulator.simulate(rioRoute,rioCatalog,LocalDate.of(2026,12,18),150,LocalDateTime.parse("2026-12-18T17:59:45"),List.of());
  check(before.fixedFreeFlowTotal().compareTo(new BigDecimal("4.90"))==0);
  check(after.fixedFreeFlowTotal().compareTo(new BigDecimal("8.10"))==0);
  check(TollRouteSimulator.simulate(rioRoute,rioCatalog,LocalDate.of(2026,12,18)).freeFlowWithoutFixedRule()==1);
  // Verify the parser against the reviewed table and detect a changed or missing cell.
  var html=new StringBuilder("00000298 2026");
  for(String line:DutraFlowTariffData.TABLE.strip().split("\\R")){
   String[] f=line.split(" ");html.append("<tr><td>").append(f[0]).append("</td><td>").append(f[1]).append("</td><td>Pico</td>");
   for(int i=2;i<f.length;i++){String[] v=f[i].split(":");html.append("<td>").append(v[0]).append("</td><td>R$ ")
    .append(v[1].replace('.',',')).append("</td>");}html.append("</tr>");
  }
  check(OfficialDutraFreeFlow.matchesOfficialAct(html.toString()));
  check(!OfficialDutraFreeFlow.matchesOfficialAct(html.toString().replaceFirst("0,524512","0,524513")));
  check(!OfficialDutraFreeFlow.matchesOfficialAct(html.substring(0,html.length()-100)));
  System.out.println(checks+" verificações da Dutra Free Flow aprovadas");
 }
}
