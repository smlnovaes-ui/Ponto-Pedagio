package br.com.pontopedagio.core;

import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.regex.*;
import javax.net.ssl.HttpsURLConnection;

/** Reads published ARTESP decisions from the São Paulo official gazette. */
public final class ArtespPublicationReader {
 private ArtespPublicationReader(){}
 private static final String API="https://do-api-web-search.doe.sp.gov.br/";
 private static final String UUID="[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";
 private static final Pattern TABLE=Pattern.compile("(?is)<table\\b[^>]*>(.*?)</table\\s*>");
 private static final Pattern ROW=Pattern.compile("(?is)<tr\\b[^>]*>(.*?)</tr\\s*>");
 private static final Pattern CELL=Pattern.compile("(?is)<(td|th)\\b([^>]*)>(.*?)</\\1\\s*>");
 private static final Pattern START=Pattern.compile("homologa e publica as tarifas de pedagio conforme o anexo 1 que deverao vigorar a partir das 00:00:00 hora de (\\d{1,2})[º°o]? de (janeiro|fevereiro|marco|abril|maio|junho|julho|agosto|setembro|outubro|novembro|dezembro) de (20\\d{2}) para as concessionarias:\\s*(.*?) conforme os respectivos contratos");
 private static final Pattern CORRECTION=Pattern.compile("retifica as tarifas de pedagio aprovadas (?:na|pela) deliberacao artesp n[º°o.]?\\s*(\\d+),.*?(?:para a|referentes a) concessionaria (.*?)(?:, para que|, em funcao|, para )");
 private static final Pattern CORRECTION_DATE=Pattern.compile("tarifas retificadas deverao vigorar a partir das 00h00 do dia (\\d{1,2})[º°o]? de (janeiro|fevereiro|marco|abril|maio|junho|julho|agosto|setembro|outubro|novembro|dezembro) de (20\\d{2})");
 private static final List<String> MONTHS=List.of("janeiro","fevereiro","marco","abril","maio","junho","julho","agosto","setembro","outubro","novembro","dezembro");
 // Exact concession aliases used in the published headings and the local catalog.
 private static final Map<String,List<String>> ALIASES=Map.ofEntries(
  Map.entry("autoban",List.of("autoban","anhanguera bandeirantes")),
  Map.entry("intervias",List.of("intervias","rodovias do interior paulista")),
  Map.entry("colinas",List.of("rodovias das colinas")),
  Map.entry("cart",List.of("cart","auto raposo tavares")),
  Map.entry("spvias",List.of("spvias","rodovias integradas do oeste")),
  Map.entry("tiete",List.of("rodovias do tiete")),
  Map.entry("imigrantes",List.of("ecovias dos imigrantes","ecovias imigrantes","ecovias dos imigrantes")),
  Map.entry("leste",List.of("ecovias do leste paulista","ecovias leste paulista","ecopistas")),
  Map.entry("oeste",List.of("rodoanel oeste")),
  Map.entry("spmar",List.of("spmar")),
  Map.entry("tamoios",List.of("rodovia dos tamoios","rodovias dos tamoios")),
  Map.entry("renovias",List.of("renovias")),
  Map.entry("rota_das_bandeiras",List.of("rota das bandeiras")),
  Map.entry("viapaulista",List.of("viapaulista","via paulista")),
  Map.entry("viarondon",List.of("viarondon","via rondon")));
 static boolean allowed(URI u){
  return u!=null&&"https".equals(u.getScheme())&&"do-api-web-search.doe.sp.gov.br".equalsIgnoreCase(u.getHost())&&
   u.getPort()==-1&&u.getUserInfo()==null&&u.getRawQuery()==null&&u.getFragment()==null&&
   u.getPath().matches("/v2/publications/"+UUID);
 }
 private static String plain(String s){
  s=s.replaceAll("(?is)<(style|script)\\b[^>]*>.*?</\\1\\s*>|<!--.*?-->"," ");
  return HtmlEntities.decode(s.replaceAll("(?is)<[^>]*>"," ")).replace('\u00a0',' ').replaceAll("\\s+"," ").strip();
 }
 private static String norm(String s){
  return RegulatoryActReader.normalized(s).replaceAll("[^a-z0-9]+"," ").strip();
 }
 private static String alias(String s){
  String n=" "+norm(s)+" ";String found=null;
  for(var e:ALIASES.entrySet())for(String a:e.getValue())if(n.contains(" "+norm(a)+" ")){
   if(found!=null&&!found.equals(e.getKey()))return "";found=e.getKey();
  }
  return found==null?"":found;
 }
 private record Key(String concession,String road,int km,String name){}
 private record Price(Key key,BigDecimal value){}
 private static String plazaName(String s){
  return norm(s).replaceFirst("^(?:praca(?: de pedagio)? |p ?[0-9]+ |[0-9]+ )","").strip();
 }
 public record Result(URI source,int number,Integer corrects,LocalDate effective,String hash,Instant observed,List<TariffRevisionLedger.Revision> revisions){
  public Result{revisions=List.copyOf(revisions);}
 }
 public record Batch(List<TariffRevisionLedger.Revision> revisions,Map<URI,URI> supersedes,boolean pending){
  public Batch{revisions=List.copyOf(revisions);supersedes=Map.copyOf(supersedes);}
 }
 /** A rectification only replaces the referenced act for matching plazas and dates. */
 public static Batch consolidate(List<Result> results,NationalTollCatalog.Catalog catalog){
  var numbers=new HashMap<Integer,Result>();var ambiguous=new HashSet<Integer>();boolean pending=false;
  for(var r:results){var prior=numbers.putIfAbsent(r.number(),r);
   if(prior!=null&&!prior.source().equals(r.source()))ambiguous.add(r.number());}
  var links=new HashMap<URI,URI>();var valid=new ArrayList<Result>();
  var blocked=new HashSet<String>();
  for(var r:results){
   var visited=new HashSet<Integer>();var node=r;boolean ok=true;
   while(true){
    if(!visited.add(node.number())||ambiguous.contains(node.number())){ok=false;break;}
    if(node.corrects()==null)break;
    var parent=numbers.get(node.corrects());
    if(parent==null||!parent.effective().equals(node.effective())){ok=false;break;}
    node=parent;
   }
   if(!ok){pending=true;for(var v:r.revisions())blocked.add(revisionKey(v));continue;}
   valid.add(r);
  }
  for(var r:valid)if(r.corrects()!=null)links.put(r.source(),numbers.get(r.corrects()).source());
  var groups=new TreeMap<String,List<TariffRevisionLedger.Revision>>();
  for(var r:valid)for(var v:r.revisions())groups.computeIfAbsent(revisionKey(v),k->new ArrayList<>()).add(v);
  var selected=new ArrayList<TariffRevisionLedger.Revision>();
  var byId=new HashMap<String,NationalTollCatalog.Toll>();
  for(var t:catalog.tolls())byId.put(t.id(),t);
  for(var entry:groups.entrySet()){
   if(blocked.contains(entry.getKey()))continue;
   var group=entry.getValue();
   var finalists=group.stream().filter(v->group.stream().noneMatch(other->
    !other.source().equals(v.source())&&descendsFrom(other.source(),v.source(),links))).toList();
   var first=finalists.get(0);
   if(finalists.stream().anyMatch(v->!v.identity().equals(first.identity())||
      v.price().compareTo(first.price())!=0||!Objects.equals(v.through(),first.through()))){
    pending=true;continue;
   }
   // Equal independent acts are deterministic. A correction is already linked to its original.
   var chosen=finalists.stream().min(Comparator.comparing(v->v.source().toString())).orElseThrow();
   var t=byId.get(chosen.identity().id());
   if(t!=null&&chosen.from().equals(t.validFrom())&&t.carTariff()!=null&&
      chosen.price().compareTo(t.carTariff())!=0&&!links.containsKey(chosen.source())&&
      !TariffReconciliation.mayReplaceOperator(t,chosen.from(),chosen.price(),chosen.source())){
    pending=true;continue;
   }
   selected.add(chosen);
  }
  return new Batch(selected,links,pending);
 }
 private static String revisionKey(TariffRevisionLedger.Revision r){return r.identity().id()+"|"+r.from();}
 /** Explicit act references only. Cycles and missing links never establish precedence. */
 public static boolean descendsFrom(URI child,URI ancestor,Map<URI,URI> links){
  var seen=new HashSet<URI>();URI current=child;
  while(current!=null&&seen.add(current)){
   if(current.equals(ancestor))return true;
   current=links.get(current);
  }
  return false;
 }
 /** Only the explicitly approved first annex and exact plaza identities are eligible. */
 public static Optional<Result> parse(URI source,byte[] bytes,Instant observed,NationalTollCatalog.Catalog catalog){
  if(!allowed(source)||bytes.length==0||bytes.length>2_000_000||observed.equals(Instant.EPOCH))return Optional.empty();
  try{
   Object json=new RoutingClient.Json(new String(bytes,StandardCharsets.UTF_8)).read();
   if(!(json instanceof Map<?,?> m)||!source.getPath().endsWith("/"+m.get("id"))||
      !norm(String.valueOf(m.get("title"))).startsWith("deliberacao artesp ")||!"Atos Normativos".equals(m.get("firstLevelSectionName"))||
      !(m.get("content") instanceof String html))return Optional.empty();
   String text=RegulatoryActReader.normalized(plain(html));
   if(text.matches("(?s).*(suspensao dos efeitos|suspender os efeitos|revogacao das tarifas|anular as tarifas).*"))return Optional.empty();
   var number=Pattern.compile("^deliberacao artesp n\\s*(\\d+)").matcher(norm(String.valueOf(m.get("title"))));
   if(!number.find())return Optional.empty();int actNumber=Integer.parseInt(number.group(1));
   var start=START.matcher(text);String scope;int day,month,year;Integer corrects=null;
   if(start.find()){
    day=Integer.parseInt(start.group(1));month=MONTHS.indexOf(start.group(2))+1;year=Integer.parseInt(start.group(3));scope=start.group(4);
   }else{
    var correction=CORRECTION.matcher(text);var date=CORRECTION_DATE.matcher(text);
    if(!correction.find()||!date.find()||date.find())return Optional.empty();
    // Re-read the sole date after checking for ambiguity.
    date=CORRECTION_DATE.matcher(text);date.find();
    corrects=Integer.parseInt(correction.group(1));scope=correction.group(2);
    day=Integer.parseInt(date.group(1));month=MONTHS.indexOf(date.group(2))+1;year=Integer.parseInt(date.group(3));
   }
   LocalDate effective=LocalDate.of(year,month,day);
   var approved=new HashSet<String>();
   for(var e:ALIASES.entrySet())for(String a:e.getValue())if((" "+norm(scope)+" ").contains(" "+norm(a)+" "))approved.add(e.getKey());
   if(approved.isEmpty())return Optional.empty();
   var prices=new HashMap<Key,BigDecimal>();var conflicts=new HashSet<Key>();
   var tables=TABLE.matcher(html);
   while(tables.find()){
    String table=tables.group(1);
    // Ignore other annexes and tables that do not explicitly label the car price.
    String tableText=norm(plain(table));
    if(!(tableText.contains("pracas de pedagio")||tableText.contains("lote praca de pedagio"))||!tableText.contains("passeio")||!tableText.contains("localizacao km"))continue;
    String concession="";var rows=ROW.matcher(table);
    while(rows.find()){
     var cells=CELL.matcher(rows.group(1));var values=new ArrayList<String>();
     while(cells.find())values.add(plain(cells.group(3)));
     // The 2026 annex also uses concession, road, plaza, km and passenger price columns.
     if(values.size()==6&&tableText.contains("concessionaria")&&tableText.contains("localizacao km")&&
        tableText.contains("lote praca de pedagio")&&tableText.contains("passeio")){
      String concessionKey=alias(values.get(0));
      var location=Pattern.compile("^(SP-\\d{3});\\s*(.+)$",Pattern.CASE_INSENSITIVE).matcher(values.get(2).strip());
      var km=Pattern.compile("^(\\d{1,3})\\+(\\d{3})$").matcher(values.get(3).strip());
      var money=Pattern.compile("^R\\$\\s*(\\d{1,4},\\d{2})$").matcher(values.get(4).strip());
      if(!concessionKey.isEmpty()&&location.matches()&&km.matches()&&money.matches()){
       int meters=Integer.parseInt(km.group(1))*1000+Integer.parseInt(km.group(2));
       var key=new Key(concessionKey,location.group(1).toUpperCase(Locale.ROOT),meters,plazaName(location.group(2)));
       var price=new BigDecimal(money.group(1).replace(',','.'));
       var old=prices.putIfAbsent(key,price);if(old!=null&&old.compareTo(price)!=0)conflicts.add(key);
      }
      continue;
     }
     if(values.size()>=4&&norm(values.get(1)).contains("pracas de pedagio")&&
       norm(values.get(3)).equals("passeio")){concession=alias(values.get(0));continue;}
     if(!approved.contains(concession)||values.size()<5)continue;
     if(values.get(2).contains("*"))continue;
     String road=values.get(1).toUpperCase(Locale.ROOT).strip();
      var km=Pattern.compile("^(\\d{1,3})\\+(\\d{3})$").matcher(values.get(3).strip());
      var money=Pattern.compile("^R\\$\\s*(\\d{1,4},\\d{2})$").matcher(values.get(4).strip());
     if(!road.matches("SP-\\d{3}")||!km.matches()||!money.matches())continue;
     int meters=Integer.parseInt(km.group(1))*1000+Integer.parseInt(km.group(2));
     var key=new Key(concession,road,meters,plazaName(values.get(2).replace("*","")));
     var price=new BigDecimal(money.group(1).replace(',','.'));
     var old=prices.putIfAbsent(key,price);if(old!=null&&old.compareTo(price)!=0)conflicts.add(key);
    }
   }
   var out=new ArrayList<TariffRevisionLedger.Revision>();String hash=TariffSourceMonitor.digest(bytes);
   for(var t:catalog.tolls()){
    if(!t.uf().equals("SP")||!TollSemantics.confirmedActive(t)||TollSemantics.kind(t)!=TollSemantics.Kind.PHYSICAL||
       t.validFrom()!=null&&effective.isBefore(t.validFrom()))continue;
    var key=new Key(alias(t.concession()),t.road(),t.kmMeters(),plazaName(t.name()));
    var price=prices.get(key);if(price==null||conflicts.contains(key))continue;
    out.add(new TariffRevisionLedger.Revision(TariffRevisionLedger.Identity.of(t),effective,null,price,source,hash,observed));
   }
   return out.isEmpty()?Optional.empty():Optional.of(new Result(source,actNumber,corrects,effective,hash,observed,out));
  }catch(RuntimeException ex){return Optional.empty();}
 }
 private static byte[] get(URI uri)throws IOException{
  if(!allowed(uri)&&!(uri.getScheme().equals("https")&&"do-api-web-search.doe.sp.gov.br".equals(uri.getHost())&&
    uri.getPort()==-1&&uri.getUserInfo()==null&&uri.getPath().equals("/v2/advanced-search/publications")))throw new IOException("Fonte inválida");
  var c=(HttpsURLConnection)uri.toURL().openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(12000);c.setReadTimeout(20000);
  c.setRequestProperty("Accept","application/json");c.setRequestProperty("User-Agent","PontoRota/0.0.73");
  try{if(c.getResponseCode()!=200)throw new IOException("DOE HTTP "+c.getResponseCode());
   try(var in=c.getInputStream();var out=new ByteArrayOutputStream()){
    byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>2_000_000)throw new IOException("Fonte extensa");out.write(b,0,n);}return out.toByteArray();
   }
  }finally{c.disconnect();}
 }
 public record Search(List<URI> documents,boolean truncated){public Search{documents=List.copyOf(documents);}}
 public static Search discover(LocalDate today)throws IOException{
  var docs=new LinkedHashSet<URI>();boolean truncated=false;
  for(String term:List.of("Novo Litoral","tarifa quilométrica","Publicação Tarifas de Pedágio","retificação da publicação das tarifas de pedágio","homologa e publica as tarifas de pedágio","suspensão tarifas pedágio","restabelece tarifas pedágio")){
   for(int page=1;page<=3;page++){
    String query="FromDate="+today.minusDays(400)+"&ToDate="+today.plusDays(60)+"&Terms="+
     URLEncoder.encode(term,"UTF-8")+"&PageNumber="+page+"&PageSize=50";
    Object obj=new RoutingClient.Json(new String(get(URI.create(API+"v2/advanced-search/publications?"+query)),StandardCharsets.UTF_8)).read();
    if(!(obj instanceof Map<?,?> m)||!(m.get("items") instanceof List<?> items))throw new IOException("Pesquisa DOE inválida");
    for(Object item:items)if(item instanceof Map<?,?> row){
     String id=String.valueOf(row.get("id")),title=norm(String.valueOf(row.get("title")));
     if(id.matches(UUID)&&title.startsWith("deliberacao artesp "))docs.add(URI.create(API+"v2/publications/"+id));
    }
    if(!Boolean.TRUE.equals(m.get("hasNextPage")))break;
    if(page==3)truncated=true;
   }
  }
  return new Search(List.copyOf(docs),truncated);
 }
 /** Search by a catalog concession name to find acts whose title omits the road or toll name. */
 public static Search discoverConcession(LocalDate today,String concession)throws IOException{
  if(concession==null||concession.isBlank()||concession.length()>100)throw new IOException("Concessão inválida");
  var docs=new LinkedHashSet<URI>();boolean truncated=false;
  for(int page=1;page<=2;page++){
   String query="FromDate="+today.minusDays(400)+"&ToDate="+today.plusDays(60)+"&Terms="+
    URLEncoder.encode(concession,"UTF-8")+"&PageNumber="+page+"&PageSize=50";
   Object obj=new RoutingClient.Json(new String(get(URI.create(API+"v2/advanced-search/publications?"+query)),StandardCharsets.UTF_8)).read();
   if(!(obj instanceof Map<?,?> m)||!(m.get("items") instanceof List<?> items))throw new IOException("Pesquisa DOE inválida");
   for(Object item:items)if(item instanceof Map<?,?> row){
    String id=String.valueOf(row.get("id")),title=norm(String.valueOf(row.get("title")));
    if(id.matches(UUID)&&title.startsWith("deliberacao artesp "))docs.add(URI.create(API+"v2/publications/"+id));
   }
   if(!Boolean.TRUE.equals(m.get("hasNextPage")))break;
   if(page==2)truncated=true;
  }
  return new Search(new ArrayList<>(docs),truncated);
 }
 /** Catalog names are search leads only, never evidence of identity. */
 public static List<String> concessionSearchTerms(NationalTollCatalog.Catalog catalog){
  var names=new TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
  for(var t:catalog.tolls())if(t.uf().equals("SP")&&TollSemantics.active(t)&&!t.concession().isBlank()){
   String name=t.concession().strip().replaceFirst("(?iu)^(concessionaria|concessionária|companhia de concessões rodoviárias do)\\s+","")
    .replaceFirst("(?iu)\\s+(?:s\\.?a\\.?|sa|ltda)\\s*$","").strip();
   if(name.length()>=4&&name.length()<=100&&!name.contains("\n"))names.add(name);
  }
  return List.copyOf(names);
 }
 public record Document(Optional<Result> result,String text,byte[] bytes){}
 public static Document fetchDocument(URI source,NationalTollCatalog.Catalog catalog)throws IOException{
  if(!allowed(source))throw new IOException("Publicação inválida");
  byte[] bytes=get(source);String text="";
  try{
   Object obj=new RoutingClient.Json(new String(bytes,StandardCharsets.UTF_8)).read();
   if(obj instanceof Map<?,?> m&&source.getPath().endsWith("/"+m.get("id"))&&m.get("content") instanceof String html)
    text=plain(html);
  }catch(RuntimeException ignored){}
  return new Document(parse(source,bytes,Instant.now(),catalog),text,bytes);
 }
 public static Optional<Result> fetch(URI source,NationalTollCatalog.Catalog catalog)throws IOException{
  if(!allowed(source))throw new IOException("Publicação inválida");
  return parse(source,get(source),Instant.now(),catalog);
 }
}
