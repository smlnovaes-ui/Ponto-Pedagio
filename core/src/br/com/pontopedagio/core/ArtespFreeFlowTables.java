package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.regex.*;

/** Extracts Free Flow leads from the images in official DOE publications. OCR is never a tariff authority. */
public final class ArtespFreeFlowTables {
 private ArtespFreeFlowTables(){}
 public enum Scope { PASSAGE, SECTION }
 public record Context(URI source,int act,LocalDate from,LocalDate through,String documentHash,Instant observed,String authorityText,List<byte[]> images){
  public Context{images=List.copyOf(images);}
 }
 public record Finding(String road,String portal,int km,String name,Scope scope,BigDecimal full,
                       LocalDate from,LocalDate through,URI source,int act,boolean reviewed){}
 private static final List<String> MONTHS=List.of("janeiro","fevereiro","marco","abril","maio","junho","julho","agosto","setembro","outubro","novembro","dezembro");
 private static final Pattern IMAGE=Pattern.compile("(?is)<img\\b[^>]*?src\\s*=\\s*[\"']data:image/png;base64,([A-Za-z0-9+/=]+)[\"']");
 private static final Pattern START=Pattern.compile("vigencia a partir de (\\d{1,2})[º°o]? de ("+String.join("|",MONTHS)+") de (20\\d{2})");
 private static final Pattern PERIOD=Pattern.compile("(\\d{2})/(\\d{2})/(20\\d{2})\\s+a\\s+(\\d{2})/(\\d{2})/(20\\d{2})");
 private static final Pattern HEADER=Pattern.compile("(?i)\\b(SP-\\d{3})\\s*[-–]\\s*(P\\d{1,3}[a-z]?)\\s*[-–]\\s*([^\\n]{0,90}?)\\s*\\(km\\s*0*(\\d{1,3})\\+(\\d{3})\\)");
 private static final Pattern ROW=Pattern.compile("(?im)^\\s*1\\s+cat[- ]?1\\s+(\\d{1,4}[,.]\\d{6,12})\\s+(\\d{1,4}[,.]\\d{2})\\s+(\\d{1,4}[,.]\\d{2})\\s*$");
 // Reviewed against the signed image in DOE act 815. The section is never treated as a fixed portal.
 private static final String MOGI_IMAGE="8ffa87f497c798492788df120ff91c9f7e5ec681e28ce1ff978e5db4da543b71";
 public static final URI MOGI_SOURCE=URI.create("https://do-api-web-search.doe.sp.gov.br/v2/publications/754262b2-18ad-4435-c322-08df2e3e9a56");
 private static String plain(String html){
  return HtmlEntities.decode(html.replaceAll("(?is)<(style|script)\\b[^>]*>.*?</\\1\\s*>|<[^>]*>"," ")).replaceAll("\\s+"," ").strip();
 }
 public static Optional<Context> context(URI source,byte[] bytes,Instant observed){
  if(!ArtespPublicationReader.allowed(source)||bytes.length==0||bytes.length>2_000_000||observed==null||observed.equals(Instant.EPOCH))return Optional.empty();
  try{
   Object obj=new RoutingClient.Json(new String(bytes,StandardCharsets.UTF_8)).read();
   if(!(obj instanceof Map<?,?> m)||!source.getPath().endsWith("/"+m.get("id"))||
      !"Atos Normativos".equals(m.get("firstLevelSectionName"))||!(m.get("content") instanceof String html))return Optional.empty();
   var title=Pattern.compile("^deliberacao artesp n[º°o.]?\\s*(\\d+)").matcher(RegulatoryActReader.normalized(String.valueOf(m.get("title"))));
   if(!title.find())return Optional.empty();
   String text=RegulatoryActReader.normalized(plain(html));
   if(!text.contains("tarifa")||!text.matches("(?s).*(homologa|publica).*")||
      text.matches("(?s).*(suspensao dos efeitos|suspender os efeitos|revogacao das tarifas|anular as tarifas).*"))return Optional.empty();
   var start=START.matcher(text);if(!start.find())return Optional.empty();
   LocalDate from=LocalDate.of(Integer.parseInt(start.group(3)),MONTHS.indexOf(start.group(2))+1,Integer.parseInt(start.group(1)));
   if(start.find())return Optional.empty();
   LocalDate through=null;var period=PERIOD.matcher(text);var ends=new HashSet<LocalDate>();
   while(period.find()){
    LocalDate a=LocalDate.of(Integer.parseInt(period.group(3)),Integer.parseInt(period.group(2)),Integer.parseInt(period.group(1)));
    LocalDate b=LocalDate.of(Integer.parseInt(period.group(6)),Integer.parseInt(period.group(5)),Integer.parseInt(period.group(4)));
    if(a.equals(from)&&!b.isBefore(a))ends.add(b);
   }
   if(ends.size()>1)return Optional.empty();if(ends.size()==1)through=ends.iterator().next();
   var images=new ArrayList<byte[]>();var im=IMAGE.matcher(html);
   while(im.find()){
    if(images.size()>=16||im.group(1).length()>500_000)return Optional.empty();
    images.add(Base64.getDecoder().decode(im.group(1)));
   }
   if(images.isEmpty())return Optional.empty();
   return Optional.of(new Context(source,Integer.parseInt(title.group(1)),from,through,TariffSourceMonitor.digest(bytes),observed,text,images));
  }catch(RuntimeException ex){return Optional.empty();}
 }
 /** Parse one image's OCR lines. A finding remains a lead until independently reviewed. */
 public static Optional<Finding> candidate(Context doc,String ocr){
  if(ocr==null||ocr.length()>20000)return Optional.empty();
  try{
   String n=RegulatoryActReader.normalized(ocr);
   if(!n.contains("tarifa")||!n.contains("avi")||!(n.contains("cobranca manual")||n.contains("cheia")))return Optional.empty();
   var h=HEADER.matcher(n);var row=ROW.matcher(n);
   if(!h.find()||!row.find())return Optional.empty();
   String road=h.group(1).toUpperCase(Locale.ROOT),portal=h.group(2).toUpperCase(Locale.ROOT),name=h.group(3).strip();
   int km=Integer.parseInt(h.group(4))*1000+Integer.parseInt(h.group(5));
   BigDecimal base=decimal(row.group(1)),full=decimal(row.group(2)),avi=decimal(row.group(3));
   if(h.find()||row.find()||full.signum()<0||base.subtract(full).abs().compareTo(new BigDecimal("0.011"))>0||
      full.multiply(new BigDecimal("0.95")).subtract(avi).abs().compareTo(new BigDecimal("0.011"))>0)return Optional.empty();
   Scope scope=name.contains("acesso")||name.contains("trecho")||portal.matches(".*[A-Z]$")?Scope.SECTION:Scope.PASSAGE;
   return Optional.of(new Finding(road,portal,km,name,scope,full,doc.from(),doc.through(),doc.source(),doc.act(),false));
  }catch(RuntimeException ex){return Optional.empty();}
 }
 /** Only a lead for a possible conflict. Direction and rule still need review. */
 public static Optional<BigDecimal> possibleCatalogPrice(Context doc,Finding f,NationalTollCatalog.Catalog catalog){
  if(f.scope()!=Scope.PASSAGE)return Optional.empty();
  String body=NationalPlazaCatalog.norm(doc.authorityText()),portal=NationalPlazaCatalog.norm(f.portal());
  var matches=catalog.tolls().stream().filter(t->t.uf().equals("SP")&&t.road().equals(f.road())&&
   t.kmMeters()==f.km()&&TollSemantics.kind(t)==TollSemantics.Kind.FREE_FLOW&&TollSemantics.confirmedActive(t)&&
   !t.concession().isBlank()&&body.contains(NationalPlazaCatalog.norm(t.concession()))&&
   Arrays.asList(NationalPlazaCatalog.norm(t.name()).split("_")).contains(portal)).toList();
  if(matches.size()!=1)return Optional.empty();
  return Optional.ofNullable(matches.get(0).verifiedTariff(1,f.from()));
 }
 private static BigDecimal decimal(String s){return new BigDecimal(s.replace(',','.'));}
 /** A pinned reviewed image is usable only with the exact official publication and effective period. */
 public static Optional<Finding> reviewed(Context doc,byte[] image){
  if(!doc.source().equals(MOGI_SOURCE)||doc.act()!=815||!doc.from().equals(LocalDate.of(2026,11,1))||
     !LocalDate.of(2027,10,31).equals(doc.through())||!TariffSourceMonitor.digest(image).equals(MOGI_IMAGE))return Optional.empty();
  return Optional.of(new Finding("SP-088","P2A",41190,"Acesso à Estrada da Pedreira",Scope.SECTION,
   new BigDecimal("0.60"),doc.from(),doc.through(),doc.source(),doc.act(),true));
 }
 /** The reviewed section is a reference only. Its endpoints require separate route evidence. */
 public static Optional<Finding> sectionReference(NationalTollCatalog.Toll t,LocalDate day){
  if(day==null||day.isBefore(LocalDate.of(2026,11,1))||day.isAfter(LocalDate.of(2027,10,31))||
     !ChatGptTollLessons.blocksFixedCharge(t))return Optional.empty();
  return Optional.of(new Finding("SP-088","P2A",41190,"Acesso à Estrada da Pedreira",Scope.SECTION,
   new BigDecimal("0.60"),LocalDate.of(2026,11,1),LocalDate.of(2027,10,31),MOGI_SOURCE,815,true));
 }
}
