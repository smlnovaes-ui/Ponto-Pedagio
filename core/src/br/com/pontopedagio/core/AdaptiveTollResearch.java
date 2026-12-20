package br.com.pontopedagio.core;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.text.Normalizer;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.*;

/** Iterative public-source research. Search results are leads, never tariff evidence. */
public final class AdaptiveTollResearch {
 private AdaptiveTollResearch() {}
 public interface Search { List<JurisdictionDiscovery.Hit> search(String query) throws IOException; }
 public interface Read { String read(URI uri) throws IOException; }
 public enum Status { CORROBORATED, CONFLICT, CANDIDATES, UNRESOLVED }
 public record Finding(URI source, URI linkedFrom, BigDecimal price, LocalDate from,
                       LocalDate through, String excerpt) {}
 public record Result(Status status,List<Finding> findings,List<String> attempts) {
  public Result { findings=List.copyOf(findings);attempts=List.copyOf(attempts); }
 }
 private static String norm(String s) {
  return Normalizer.normalize(s,Normalizer.Form.NFD).replaceAll("\\p{M}","")
   .toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+"," ").strip().replaceAll("\\s+"," ");
 }
 private static String plain(String s) {
  return HtmlEntities.decode(s.replaceAll("(?is)<(script|style)\\b[^>]*>.*?</\\1>"," ")
   .replaceAll("(?i)</?(?:tr|p|li|div|br|h[1-6])\\b[^>]*>","\n")
   .replaceAll("(?i)</?(?:td|th)\\b[^>]*>"," | ")
   .replaceAll("(?s)<[^>]+>"," "));
 }
 private static final Pattern MONEY=Pattern.compile("R\\$\\s*(\\d{1,4}(?:\\.\\d{3})*,\\d{2})(?!\\d)");
 private static final Pattern DATE=Pattern.compile(
  "(?iu)(?:vigente a partir de|vigora(?:r)? a partir de|vigor a partir de|vigência a partir de|vigencia a partir de|cobrança a partir de|cobranca a partir de|a partir de|entra em vigor (?:em|no dia)|zero hora do dia)\\s+(\\d{2}/\\d{2}/\\d{4})");
 private static final Pattern END=Pattern.compile("(?iu)(?:até|ate|inclusive até)\\s+(\\d{2}/\\d{2}/\\d{4})");
 private static final Pattern LINK=Pattern.compile("(?is)<a\\b[^>]*?href\\s*=\\s*[\"']([^\"']+)[\"'][^>]*>(.*?)</a>");
 private static final List<String> MONTHS=List.of("janeiro","fevereiro","marco","abril","maio","junho",
  "julho","agosto","setembro","outubro","novembro","dezembro");
 private static final Pattern LONG_DATE=Pattern.compile(
  "(?iu)(?:a partir de|entra em vigor em|zero hora do dia)\\s+(\\d{1,2})[º°]?\\s+de\\s+([\\p{L}]+)\\s+de\\s+(20\\d{2})");
 private static Optional<LocalDate> effective(String text) {
  var found=new HashSet<LocalDate>();var numeric=DATE.matcher(text);
  try {
   while(numeric.find())found.add(date(numeric.group(1)));
   var written=LONG_DATE.matcher(text);
   while(written.find()){
    String month=Normalizer.normalize(written.group(2),Normalizer.Form.NFD).replaceAll("\\p{M}","").toLowerCase(Locale.ROOT);
    int index=MONTHS.indexOf(month);if(index<0)return Optional.empty();
    found.add(LocalDate.of(Integer.parseInt(written.group(3)),index+1,Integer.parseInt(written.group(1))));
   }
  }catch(RuntimeException e){return Optional.empty();}
  return found.size()==1?Optional.of(found.iterator().next()):Optional.empty();
 }
 private static LocalDate date(String s) {
  return LocalDate.parse(s,DateTimeFormatter.ofPattern("dd/MM/uuuu")
   .withResolverStyle(java.time.format.ResolverStyle.STRICT));
 }
 private static String road(String s) { return norm(s).replace(" ",""); }
 private static boolean containsRoad(String text,String road) {
  String r=road(road);
  if(r.length()<4)return false;
  return Pattern.compile("(?<![a-z0-9])"+Pattern.quote(r.substring(0,2))+
   "[ -]?"+Pattern.quote(r.substring(2))+"(?![a-z0-9])").matcher(norm(text)).find()
   || Pattern.compile("(?<![a-z0-9])"+Pattern.quote(r)+"(?![a-z0-9])").matcher(norm(text)).find();
 }
 private static boolean nameIn(String text,String name) {
  String n=norm(name);return n.length()>=4&&(" "+norm(text)+" ").contains(" "+n+" ");
 }
 private static boolean kmIn(String text,int km) {
  var m=Pattern.compile("(?iu)\\bkm\\s*(\\d{1,4}(?:[.,]\\d{1,3})?)").matcher(text);
  while(m.find())try {
   if(new BigDecimal(m.group(1).replace(',','.')).movePointRight(3).intValueExact()==km)return true;
  } catch(RuntimeException ignored) {}
  return false;
 }
 /** Only explicit labels on a government page authorize a new operator origin. */
 static List<URI> operatorLinks(URI base,String html,String concession) {
  if(!JurisdictionDiscovery.official(base))return List.of();
  var out=new LinkedHashSet<URI>();var m=LINK.matcher(html);
  while(m.find())try {
   String label=norm(plain(m.group(2)));
   boolean explicit=label.equals("site oficial da concessionaria")||label.equals("site da concessionaria")
    ||(!concession.isBlank()&&(label.equals(norm(concession))||label.equals("site oficial "+norm(concession))));
   if(!explicit)continue;
   URI u=base.resolve(HtmlEntities.decode(m.group(1))).normalize();
   if(u.getFragment()!=null)u=URI.create(u.toString().split("#",2)[0]);
   if(JurisdictionDiscovery.publicHttps(u)&&!JurisdictionDiscovery.official(u))out.add(u);
  }catch(RuntimeException ignored){}
  return List.copyOf(out);
 }
 private static List<String> tableRows(String html,NationalTollCatalog.Toll toll) {
  var out=new ArrayList<String>();
  var tables=Pattern.compile("(?is)<table\\b[^>]*>(.*?)</table>").matcher(html);
  var rows=Pattern.compile("(?is)<tr\\b[^>]*>(.*?)</tr>");
  var headers=Pattern.compile("(?is)<th\\b[^>]*>(.*?)</th>");
  var cells=Pattern.compile("(?is)<td\\b[^>]*>(.*?)</td>");
  while(tables.find()) {
   var r=rows.matcher(tables.group(1));List<String> header=List.of();
   while(r.find()) {
    var h=headers.matcher(r.group(1));var names=new ArrayList<String>();
    while(h.find())names.add(norm(plain(h.group(1))));
    if(!names.isEmpty()){header=List.copyOf(names);continue;}
    var c=cells.matcher(r.group(1));var values=new ArrayList<String>();
    while(c.find())values.add(plain(c.group(1)).strip());
    if(header.isEmpty()||header.size()!=values.size())continue;
    int price=-1,km=-1;
    for(int i=0;i<header.size();i++){
     String label=header.get(i);
     if(label.matches("categoria 1(?: automovel)?|cat 1|automovel|veiculo de passeio")){
      if(price!=-1){price=-2;break;}price=i;
     }
     if(label.matches("km|quilometro|localizacao km"))km=i;
    }
    if(price<0||km<0)continue;
    String row=String.join(" | ",values);
    if(!nameIn(row,toll.name())||!containsRoad(row,toll.road()))continue;
    String marker=values.get(km).replace('+','.');
    String amount=values.get(price).strip();
    if(!marker.matches("\\d{1,4}(?:[.,]\\d{1,3})?")||
       !amount.matches("(?:R\\$\\s*)?\\d{1,4},\\d{2}"))continue;
    out.add(row+" | km "+marker+" | automóvel "+(amount.startsWith("R$")?amount:"R$ "+amount));
   }
  }
  return out;
 }
 /** Strict single-price rows only. A document date alone never proves a tariff. */
 static List<Finding> extract(NationalTollCatalog.Toll toll,LocalDate day,URI source,URI linkedFrom,String body) {
  if(body==null||body.length()>2_000_000)return List.of();
  String text=plain(body);
  var effective=effective(text);if(effective.isEmpty())return List.of();
  LocalDate from=effective.get();
  LocalDate through=null;var end=END.matcher(text);
  try { if(end.find()){through=date(end.group(1));if(end.find()||through.isBefore(from))return List.of();} }
  catch(RuntimeException e){return List.of();}
  if(day.isBefore(from)||through!=null&&day.isAfter(through))return List.of();
  var out=new ArrayList<Finding>();
  var candidateRows=new ArrayList<>(Arrays.asList(text.split("\\R")));
  if(body.contains("<table")||body.contains("<TABLE"))candidateRows.addAll(tableRows(body,toll));
  for(String row:candidateRows) {
   if(row.length()>700||!nameIn(row,toll.name())||!containsRoad(row,toll.road())||
      !kmIn(row,toll.kmMeters()))continue;
   String n=norm(row);
   if(!n.matches("(?s).*\\b(automovel|automoveis|passeio|categoria 1)\\b.*")||
      n.matches("(?s).*\\b(desconto|tag|duf|dbt|comercial|isencao|proporcional)\\b.*"))continue;
   var money=MONEY.matcher(row);if(!money.find())continue;
   String amount=money.group(1);if(money.find())continue;
   try { out.add(new Finding(source,linkedFrom,new BigDecimal(amount.replace(".","").replace(',','.')),from,through,row.strip())); }
   catch(RuntimeException ignored){}
  }
  return List.copyOf(out);
 }
 public record PlazaLead(String name,String road,String uf,int kmMeters,URI source) {}
 private static Optional<Integer> marker(String raw) {
  String s=raw.strip().replace("km","").replace("KM","").strip();
  try {
   if(s.matches("\\d{1,4}\\+\\d{3}"))s=s.replace('+','.');
   else if(!s.matches("\\d{1,4}(?:[.,]\\d{1,3})?"))return Optional.empty();
   return Optional.of(new BigDecimal(s.replace(',','.')).movePointRight(3).intValueExact());
  }catch(RuntimeException e){return Optional.empty();}
 }
 /** Read explicitly labelled location tables. A lead never establishes a crossing. */
 public static List<PlazaLead> locations(URI source,String body,String road) {
  if(!JurisdictionDiscovery.official(source)||body==null||body.length()>2_000_000)return List.of();
  var found=new LinkedHashMap<String,PlazaLead>();
  var tables=Pattern.compile("(?is)<table\\b[^>]*>(.*?)</table>").matcher(body);
  var rows=Pattern.compile("(?is)<tr\\b[^>]*>(.*?)</tr>");
  var cells=Pattern.compile("(?is)<(?:td|th)\\b[^>]*>(.*?)</(?:td|th)>");
  while(tables.find()){
   var r=rows.matcher(tables.group(1));int name=-1,rd=-1,uf=-1,km=-1;
   while(r.find()){
    var c=cells.matcher(r.group(1));var v=new ArrayList<String>();
    while(c.find())v.add(plain(c.group(1)).strip().replace("|","").strip());
    if(v.isEmpty())continue;
    if(r.group(1).toLowerCase(Locale.ROOT).contains("<th")){
     name=rd=uf=km=-1;
     for(int i=0;i<v.size();i++){
      String n=norm(v.get(i));
      if(n.matches("praca|praca de pedagio|nome da praca|ponto de cobranca"))name=i;
      if(n.matches("rodovia|br sp|via"))rd=i;
      if(n.matches("uf|estado"))uf=i;
      if(n.matches("km|quilometro|localizacao km|km de referencia"))km=i;
     }
     continue;
    }
    if(name<0||rd<0||uf<0||km<0||Math.max(Math.max(name,rd),Math.max(uf,km))>=v.size())continue;
    if(!containsRoad(v.get(rd),road)||!v.get(uf).strip().matches("[A-Z]{2}"))continue;
    var k=marker(v.get(km));String n=v.get(name).strip();
    if(k.isEmpty()||n.length()<3||n.length()>100)continue;
    var lead=new PlazaLead(n,road,v.get(uf).strip(),k.get(),source);
    found.putIfAbsent(norm(n)+"|"+lead.uf()+"|"+k.get(),lead);
   }
  }
  return List.copyOf(found.values());
 }
 /** Search every named road in the selected geometry, including roads absent from the catalog. */
 public static List<PlazaLead> discoverLocations(Set<String> roads,LocalDate day,Search search,Read read) {
  var found=new LinkedHashMap<String,PlazaLead>();
  for(String road:new TreeSet<>(roads)){
   if(!road.matches("(BR|[A-Z]{2})-[0-9]{2,3}[A-Z]?"))continue;
   var seen=new HashSet<URI>();int pages=0;
   for(String query:List.of(road+" praças de pedágio localização km concessionária ANTT ARTESP",
                             road+" rodovia praças de pedágio tabela localização "+day.getYear())){
    List<JurisdictionDiscovery.Hit> hits;
    try{hits=search.search(query);}catch(IOException|RuntimeException e){continue;}
    for(var hit:hits){
     URI u=hit.url();if(pages>=4)break;
     if(!JurisdictionDiscovery.official(u)||!seen.add(u))continue;
     pages++;
     try{
      for(var lead:locations(u,read.read(u),road))
       found.putIfAbsent(road+"|"+lead.uf()+"|"+lead.kmMeters()+"|"+norm(lead.name()),lead);
     }catch(IOException|RuntimeException ignored){}
    }
   }
  }
  return List.copyOf(found.values());
 }
 private record Page(URI uri,URI parent){}
 public static Result investigate(NationalTollCatalog.Toll toll,LocalDate day,Search search,Read read,int queryLimit,int pageLimit) {
  return investigate(toll,day,search,read,queryLimit,pageLimit,List.of());
 }
 public static Result investigate(NationalTollCatalog.Toll toll,LocalDate day,Search search,Read read,
                                  int queryLimit,int pageLimit,List<URI> seeds) {
  Objects.requireNonNull(toll);Objects.requireNonNull(day);
  if(queryLimit<1||queryLimit>8||pageLimit<1||pageLimit>16)throw new IllegalArgumentException("Limite inválido");
  String km=BigDecimal.valueOf(toll.kmMeters(),3).stripTrailingZeros().toPlainString().replace('.',',');
  String scope=toll.road()+" "+toll.uf()+" km "+km+" "+toll.name();
  var queries=new ArrayDeque<String>();
  queries.add(scope+" tarifa pedágio automóvel resolução "+day.getYear());
  queries.add(toll.road()+" "+toll.uf()+" "+toll.name()+" concessionária tarifa vigência");
  queries.add(scope+" reajuste suspensão restabelecimento");
  var queried=new HashSet<String>();var seen=new HashSet<URI>();
  var queue=new ArrayDeque<Page>();var findings=new ArrayList<Finding>();var attempts=new ArrayList<String>();
  for(URI seed:seeds)if(JurisdictionDiscovery.official(seed)&&!seen.contains(seed))
   queue.addLast(new Page(seed,null));
  int q=0;
  while((!queries.isEmpty()&&q<queryLimit||!queue.isEmpty())&&seen.size()<pageLimit) {
   if(queue.isEmpty()) {
    String query=queries.removeFirst();if(!queried.add(query))continue;q++;
    try {
     var hits=search.search(query);attempts.add("Busca: "+query);
     for(var hit:hits.stream().limit(10).toList())
      if(JurisdictionDiscovery.official(hit.url())&&!seen.contains(hit.url()))
       queue.add(new Page(hit.url(),null));
    }catch(IOException|RuntimeException e){attempts.add("Busca indisponível: "+query);}
    continue;
   }
   Page page=queue.removeFirst();if(!seen.add(page.uri()))continue;
   try {
    String body=read.read(page.uri());
    var found=extract(toll,day,page.uri(),page.parent(),body);findings.addAll(found);
    attempts.add((found.isEmpty()?"Sem tarifa comprovada: ":"Tarifa candidata: ")+page.uri());
    if(page.parent()==null) {
     for(URI u:(nameIn(plain(body),toll.concession())||
       containsRoad(plain(body),toll.road())&&nameIn(plain(body),toll.name())
       ?operatorLinks(page.uri(),body,toll.concession()):List.<URI>of()))
      if(!seen.contains(u))queue.addFirst(new Page(u,page.uri()));
     // Follow up on a concession identified in an official page.
     if(!toll.concession().isBlank()&&nameIn(plain(body),toll.concession()))
      queries.addFirst(toll.concession()+" "+scope+" tarifa oficial reajuste "+day.getYear());
    }
   }catch(IOException|RuntimeException e){attempts.add("Fonte indisponível: "+page.uri());}
  }
  var amounts=new HashSet<BigDecimal>();for(var f:findings)amounts.add(f.price().stripTrailingZeros());
  boolean government=findings.stream().anyMatch(f->f.linkedFrom()==null&&JurisdictionDiscovery.official(f.source()));
  boolean operator=findings.stream().anyMatch(f->f.linkedFrom()!=null);
  Status status=amounts.size()>1?Status.CONFLICT:government&&operator?Status.CORROBORATED:
    findings.isEmpty()?Status.UNRESOLVED:Status.CANDIDATES;
  return new Result(status,findings,attempts);
 }
}
