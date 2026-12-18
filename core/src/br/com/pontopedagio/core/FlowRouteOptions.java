package br.com.pontopedagio.core;

import java.time.*;
import java.util.*;

/** Optional, explicitly supplied trip information for the route simulator. */
public record FlowRouteOptions(LocalDateTime departure,List<OfficialDutraFreeFlow.Traversal> traversals) {
 public FlowRouteOptions { traversals=List.copyOf(traversals); }
 public static FlowRouteOptions empty(){return new FlowRouteOptions(null,List.of());}
 /** One line per segment. Optional final fields specify entry and exit in road metres. */
 public static FlowRouteOptions parse(String departure,String lines,boolean confirmed){
  LocalDateTime start=departure==null||departure.isBlank()?null:LocalDateTime.parse(departure.strip());
  var out=new ArrayList<OfficialDutraFreeFlow.Traversal>();
  if(lines!=null&&!lines.isBlank()){
   if(!confirmed)throw new IllegalArgumentException("Confirme os trechos expressos e a ausência de isenção.");
   for(String line:lines.strip().split("\\R")){
    String[] parts=line.strip().split("@",-1);
    if(parts.length!=3&&parts.length!=5)throw new IllegalArgumentException("Use TRECHO@AAAA-MM-DDTHH:mm@TIPO ou acrescente @ENTRADA_M@SAIDA_M");
    var segment=OfficialDutraFreeFlow.Segment.valueOf(parts[0].strip().toUpperCase(Locale.ROOT));
    var time=LocalDateTime.parse(parts[1].strip());
    var type=OfficialDutraFreeFlow.DayType.valueOf(parts[2].strip().toUpperCase(Locale.ROOT));
    var traversal=parts.length==3?new OfficialDutraFreeFlow.Traversal(segment,time,type,true):
      new OfficialDutraFreeFlow.Traversal(segment,time,type,true,Integer.parseInt(parts[3].strip()),Integer.parseInt(parts[4].strip()));
    if(!traversal.valid())throw new IllegalArgumentException("Entrada e saída incompatíveis com o sentido do trecho.");
    out.add(traversal);
   }
  }
  return new FlowRouteOptions(start,out);
 }
}
