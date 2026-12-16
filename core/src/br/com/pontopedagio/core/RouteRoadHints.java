package br.com.pontopedagio.core;
import java.util.*;
/** OSRM step refs are geographic leads only. No inferencing of UF or increasing kilometre direction from a bearing. */
public final class RouteRoadHints {
 private RouteRoadHints(){}
 public record Step(Set<String> roads,String name,List<GeoRouteMatcher.Coordinate> geometry,double seconds){public Step{roads=Set.copyOf(roads);geometry=List.copyOf(geometry);}}
 public static List<List<Step>> parse(String text){
  if(text==null||text.length()>4_000_000)throw new IllegalArgumentException("Resposta extensa");
  Object obj=new RoutingClient.Json(text).read();if(!(obj instanceof Map<?,?> root)||!"Ok".equals(root.get("code"))||!(root.get("routes") instanceof List<?> routes)||routes.isEmpty()||routes.size()>10)throw new IllegalArgumentException("Rota inválida");
  var out=new ArrayList<List<Step>>();int points=0;
  for(var r:routes){if(!(r instanceof Map<?,?> route)||!(route.get("legs") instanceof List<?> legs))throw new IllegalArgumentException("Trechos ausentes");
   var steps=new ArrayList<Step>();
   for(var l:legs){if(!(l instanceof Map<?,?> leg)||!(leg.get("steps") instanceof List<?> raw))throw new IllegalArgumentException("Passos ausentes");
    for(var x:raw){if(!(x instanceof Map<?,?> s)||!(s.get("geometry") instanceof String line)||!(s.get("duration") instanceof Number duration))throw new IllegalArgumentException("Passo inválido");
     double d=duration.doubleValue();if(!Double.isFinite(d)||d<0)throw new IllegalArgumentException("Duração inválida");
     String name=s.get("name") instanceof String v?v:"";String ref=s.get("ref") instanceof String v?v:"";
     if(d==0)continue;var geom=OpenRouting.decode(line);points+=geom.size();if(points>200000)throw new IllegalArgumentException("Geometria extensa");
     // References can contain spaces instead of hyphens; normalize only explicit road codes.
     var roads=new LinkedHashSet<String>();
     var roadCode=java.util.regex.Pattern.compile("(?i)\\b([A-Z]{2})[- ]?([0-9]{1,3})\\b");
     for(String label:List.of(ref,name)){var m=roadCode.matcher(label);while(m.find())roads.add(NationalPlazaCatalog.normalizeRoad(m.group(1)+"-"+m.group(2)));}
     steps.add(new Step(roads,name,geom,d));
    }
   }out.add(List.copyOf(steps));
  }return List.copyOf(out);
 }
}
