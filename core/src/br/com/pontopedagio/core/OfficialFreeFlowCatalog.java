package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Conservative reader for the public ANTT Free Flow page: portal locations only, never inferred tariffs. */
public final class OfficialFreeFlowCatalog {
 private OfficialFreeFlowCatalog(){}
 public static final String SOURCE_URL="https://www.gov.br/antt/pt-br/free-flow/free-flow/";

 private record RoadRef(String road,String uf){}
 private static final Pattern ROAD=Pattern.compile("(?iu)\\b([A-Z]{2}-\\d{1,3})(?:\\s*/\\s*([A-Z]{2}))?\\b");
 private static final Pattern POINT=Pattern.compile("(?iu)\\bkm\\s*(\\d{1,4}(?:[.,]\\d{1,3})?)\\s+([\\p{L}][\\p{L} .'-]{0,60}?)(?:\\s*·\\s*(cresc(?:ente)?\\.?|decr(?:escente)?\\.?))?(?=\\s+km\\s*|\\s*$)");

 public static NationalTollCatalog.ParseResult parse(String body,Instant retrievedAt){
  Objects.requireNonNull(body);Objects.requireNonNull(retrievedAt);
  if(body.length()>4_000_000)throw new IllegalArgumentException("página Free Flow extensa");
  Map<String,NationalTollCatalog.Toll> rows=new LinkedHashMap<>();
  int rejected=0;RoadRef current=null;String concession="";
  for(String raw:text(body).split("\\R")){
   String line=raw.replaceAll("[ \\t]+"," ").strip();
   if(line.isBlank())continue;
   List<RoadRef> references=roads(line);
   if(!references.isEmpty()&&!line.toLowerCase(Locale.ROOT).startsWith("km ")){
    current=references.size()==1?references.get(0):null;
    concession=concession(line);
   }
   if(current==null)continue;
   Matcher points=POINT.matcher(line);
   while(points.find())try{
    int km=meters(points.group(1));
    String municipality=cleanMunicipality(points.group(2));
    if(municipality.isBlank())throw new IllegalArgumentException("município ausente");
    String direction=direction(points.group(3));
    String name="Pórtico Free Flow "+current.road()+" km "+String.format(Locale.ROOT,"%.3f",km/1000d)+(direction.isBlank()?"":" "+direction);
    String key=current.road()+"|"+current.uf()+"|"+km+"|"+NationalPlazaCatalog.norm(municipality)+"|"+NationalPlazaCatalog.norm(direction);
    rows.putIfAbsent(key,new NationalTollCatalog.Toll("",name,concession,current.road(),current.uf(),municipality,km,"","",
     "ANTT",direction,"Free Flow","Ativa",Map.of(),null,null,NationalTollCatalog.SourceKind.OFFICIAL_ANTT,SOURCE_URL,retrievedAt));
   }catch(RuntimeException ex){rejected++;}
  }
  if(rows.isEmpty())throw new IllegalArgumentException("página Free Flow sem pórticos legíveis");
  Set<String> ufs=new LinkedHashSet<>();rows.values().forEach(t->ufs.add(t.uf()));
  return new NationalTollCatalog.ParseResult(new NationalTollCatalog.Catalog(new ArrayList<>(rows.values()),retrievedAt,rejected,ufs),rows.size()+rejected,rejected);
 }

 private static List<RoadRef> roads(String line){
  Map<String,RoadRef> found=new LinkedHashMap<>();Matcher matcher=ROAD.matcher(line);
  while(matcher.find())try{
   String road=NationalPlazaCatalog.normalizeRoad(matcher.group(1));
   String uf=matcher.group(2)==null?"":matcher.group(2).toUpperCase(Locale.ROOT);
   if(uf.isBlank()&&NationalTollCatalog.ALL_UFS.contains(road.substring(0,2)))uf=road.substring(0,2);
   if(!NationalTollCatalog.ALL_UFS.contains(uf))continue;
   found.putIfAbsent(road+"|"+uf,new RoadRef(road,uf));
  }catch(RuntimeException ignored){}
  return List.copyOf(found.values());
 }
 private static String text(String html){
  String plain=html.replaceAll("(?is)<script\\b[^>]*>.*?</script>"," ").replaceAll("(?is)<style\\b[^>]*>.*?</style>"," ");
  plain=plain.replaceAll("(?i)<br\\s*/?>","\\n").replaceAll("(?i)</(?:p|div|li|h[1-6]|tr|td|th)>","\\n").replaceAll("(?s)<[^>]+>"," ");
  return HtmlEntities.decode(plain).replace('\u00a0',' ');
 }
 private static int meters(String raw){
  return new BigDecimal(raw.replace(',','.')).movePointRight(3).intValueExact();
 }
 private static String cleanMunicipality(String raw){
  String value=raw==null?"":raw.replaceAll("\\s+"," ").strip();
  value=value.replaceAll("(?iu)\\b(cresc(?:ente)?|decr(?:escente)?)\\.?$","").strip();
  return value;
 }
 private static String direction(String raw){
  if(raw==null)return "";
  String value=NationalPlazaCatalog.norm(raw);
  if(value.startsWith("cresc"))return "Crescente";
  if(value.startsWith("decr"))return "Decrescente";
  return "";
 }
 private static String concession(String line){
  String[] parts=line.split("·");if(parts.length<2)return "";
  String candidate=parts[1].replaceAll("(?iu)\\b\\d+\\s+pórticos?.*","").strip();
  return candidate.length()>80?"":candidate;
 }
}
