package br.com.pontopedagio.core;

import java.time.*;
import java.util.*;

/** Optional, explicitly supplied trip information for the route simulator. */
public record FlowRouteOptions(LocalDateTime departure,List<OfficialDutraFreeFlow.Traversal> traversals) {
 public FlowRouteOptions { traversals=List.copyOf(traversals); }
 public static FlowRouteOptions empty(){return new FlowRouteOptions(null,List.of());}
 /** One line per confirmed full segment: RJ1@2026-12-18T08:00@UTIL. */
 public static FlowRouteOptions parse(String departure,String lines,boolean confirmed){
  LocalDateTime start=departure==null||departure.isBlank()?null:LocalDateTime.parse(departure.strip());
  var out=new ArrayList<OfficialDutraFreeFlow.Traversal>();
  if(lines!=null&&!lines.isBlank()){
   if(!confirmed)throw new IllegalArgumentException("Confirme os trechos expressos e a ausência de isenção.");
   for(String line:lines.strip().split("\\R")){
    String[] parts=line.strip().split("@",-1);
    if(parts.length!=3)throw new IllegalArgumentException("Use TRECHO@AAAA-MM-DDTHH:mm@TIPO");
    var segment=OfficialDutraFreeFlow.Segment.valueOf(parts[0].strip().toUpperCase(Locale.ROOT));
    var time=LocalDateTime.parse(parts[1].strip());
    var type=OfficialDutraFreeFlow.DayType.valueOf(parts[2].strip().toUpperCase(Locale.ROOT));
    out.add(new OfficialDutraFreeFlow.Traversal(segment,time,type,true));
   }
  }
  return new FlowRouteOptions(start,out);
 }
}
