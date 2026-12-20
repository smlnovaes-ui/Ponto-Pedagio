package br.com.pontopedagio.core;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;
import java.util.regex.*;

/** Searches by road segment. Search snippets are leads; only source text supplies evidence. */
public final class JurisdictionDiscovery {
 private JurisdictionDiscovery(){}
 public record Segment(String road,String uf,int kmMeters,LocalDate date) {
  public Segment {
   road=road.strip().toUpperCase(Locale.ROOT).replaceAll("[ _]","-");
   uf=uf.strip().toUpperCase(Locale.ROOT);
   if(!road.matches("(BR|[A-Z]{2})-[0-9]{2,3}[A-Z]?")||
      !uf.matches("[A-Z]{2}")||kmMeters<0||date==null)throw new IllegalArgumentException("Trecho inválido");
  }
  public String km(){return java.math.BigDecimal.valueOf(kmMeters,3).stripTrailingZeros().toPlainString().replace('.',',');}
 }
 public record Hit(URI url,String title){}
 public enum Period { WITHIN_EXPLICIT_RANGE, OUTSIDE_EXPLICIT_RANGE, UNKNOWN }
 public record Evidence(URI source,String excerpt,String regulator,String operator,Period period){}
 public record PriceHint(URI source,URI linkedFrom,java.math.BigDecimal amount,String excerpt){}
 public enum Status { CANDIDATES, CONFLICT, UNRESOLVED }
 public record Result(Status status,List<Evidence> evidence,List<Hit> documents,List<PriceHint> prices,List<String> attempts) {
  public Result { evidence=List.copyOf(evidence);attempts=List.copyOf(attempts); }
 }
 public interface Search { List<Hit> search(String query)throws IOException; }
 public interface Read { String read(URI url)throws IOException; }

 /** Only government HTTPS documents are read automatically. Search results alone are never evidence. */
 public static boolean official(URI u){
  if(u==null||!"https".equalsIgnoreCase(u.getScheme())||u.getHost()==null||
     u.getUserInfo()!=null||u.getPort()!=-1||u.getFragment()!=null||u.toString().length()>2048)return false;
  String h=u.getHost().toLowerCase(Locale.ROOT);
  return h.endsWith(".gov.br")||h.equals("gov.br");
 }
 private static String norm(String s){
  return java.text.Normalizer.normalize(s,java.text.Normalizer.Form.NFD)
   .replaceAll("\\p{M}","").toLowerCase(Locale.ROOT);
 }
 private static String plain(String html){
  return HtmlEntities.decode(html.replaceAll("(?is)<(script|style)\\b[^>]*>.*?</\\1>"," ")
   .replaceAll("(?i)</?(?:p|div|tr|li|h[1-6]|br)\\b[^>]*>","\n")
   .replaceAll("(?s)<[^>]+>"," "));
 }
 private static final Pattern REG=Pattern.compile("(?iu)(?:fiscaliza(?:ção|cao|dora|dor)|(?:agência|agencia) reguladora|regulador(?:a)?|regulação|regulacao)\\s*[:–-]\\s*([^;|\\n.]{3,120})");
 private static final Pattern OP=Pattern.compile("(?iu)(?:concessionária|concessionaria|operadora|concessionário|concessionario)\\s*[:–-]\\s*([^;|\\n.]{3,120})");
 private static final Pattern REG_PROSE=Pattern.compile("(?iu)(?:fiscalizad[oa]|regulad[oa])\\s+pela\\s+((?:agência|agencia)\\s+[^;|\\n.]{3,110}|[A-Z]{3,12}\\b)");
 private static final Pattern OP_PROSE=Pattern.compile("(?iu)(?:concedid[oa]|operad[oa]|administrad[oa])\\s+pel[ao]\\s+(?:concessionária\\s+)?([^;|\\n.]{3,100})");
 private static final Pattern RANGE=Pattern.compile("(?i)\\bkm\\s*(\\d{1,4}(?:[.,]\\d{1,3})?)(?:\\s*(?:a|até|ate|ao|–|-)\\s*(?:o\\s*)?(?:km\\s*)?(\\d{1,4}(?:[.,]\\d{1,3})?))?");
 private static final Pattern LINK=Pattern.compile("(?is)<a\\b[^>]*?href\\s*=\\s*[\"']([^\"']+)[\"'][^>]*>(.*?)</a>");
 /** An operator link must be explicitly labelled on a government page with segment evidence. */
 private static List<URI> operatorLinks(URI source,String document){
  var links=new LinkedHashSet<URI>();var m=LINK.matcher(document);
  while(m.find())try{
   String label=norm(plain(m.group(2))).replaceAll("\\s+"," ").strip();
   if(!label.equals("site oficial da concessionaria")&&!label.equals("site da concessionaria"))continue;
   URI u=source.resolve(HtmlEntities.decode(m.group(1))).normalize();
   if(u.getFragment()!=null)u=URI.create(u.toString().split("#",2)[0]);
   if(publicHttps(u)&&!official(u))links.add(u);
  }catch(RuntimeException ignored){}
  return List.copyOf(links);
 }
 public static boolean publicHttps(URI u){
  return u!=null&&"https".equalsIgnoreCase(u.getScheme())&&u.getHost()!=null&&u.getUserInfo()==null&&
   u.getPort()==-1&&u.getFragment()==null&&u.toString().length()<=2048&&u.getHost().contains(".")&&u.getHost().matches("(?i)[a-z0-9.-]+")&&
   !u.getHost().matches("(?i)(localhost|.*\\.localhost|[0-9.]+)");
 }
 private static final Pattern PRICE=Pattern.compile(
  "(?iu)(?:tarifa\\s+integral\\s+(?:de\\s+)?(?:autom[oó]vel|autom[oó]veis|categoria\\s*1)|"+
  "(?:autom[oó]vel|autom[oó]veis|categoria\\s*1)\\s*[-–:;|]\\s*tarifa\\s+integral)\\s*[:–|=-]?\\s*R\\$\\s*(\\d{1,4},\\d{2})(?!\\d)");
 private static final Pattern PERIOD=Pattern.compile(
  "(?iu)vig[eê]ncia\\s*(?:de|:)?\\s*(\\d{2}/\\d{2}/\\d{4}|\\d{4}-\\d{2}-\\d{2})\\s*(?:a|até|até o dia|–|-)\\s*(\\d{2}/\\d{2}/\\d{4}|\\d{4}-\\d{2}-\\d{2})");
 private static LocalDate date(String s){
  return s.contains("/")?LocalDate.parse(s,java.time.format.DateTimeFormatter.ofPattern("dd/MM/uuuu")
   .withResolverStyle(java.time.format.ResolverStyle.STRICT)):LocalDate.parse(s);
 }
 private static Period period(String text,LocalDate day){
  var m=PERIOD.matcher(text);if(!m.find())return Period.UNKNOWN;
  try{
   LocalDate from=date(m.group(1)),to=date(m.group(2));
   if(to.isBefore(from)||m.find())return Period.UNKNOWN;
   return day.isBefore(from)||day.isAfter(to)?Period.OUTSIDE_EXPLICIT_RANGE:Period.WITHIN_EXPLICIT_RANGE;
  }catch(RuntimeException e){return Period.UNKNOWN;}
 }
 private static int meters(String s){return new java.math.BigDecimal(s.replace(',','.')).movePointRight(3).intValueExact();}
 private static String field(Pattern p,String s){var m=p.matcher(s);return m.find()?m.group(1).strip():"";}
 private static boolean matchesScope(Segment segment,String paragraph){
  String n=norm(paragraph);
  if(n.length()>2500||!Pattern.compile("(?<![a-z0-9])"+Pattern.quote(norm(segment.road()).substring(0,2))+"[ -]?"+Pattern.quote(norm(segment.road()).substring(3))+"(?![a-z0-9])").matcher(n).find()||
     !Pattern.compile("\\b"+norm(segment.uf())+"\\b").matcher(n).find())return false;
  var km=RANGE.matcher(n);
  while(km.find())try{
   int a=meters(km.group(1)),b=km.group(2)==null?a:meters(km.group(2));
   if(segment.kmMeters()>=Math.min(a,b)&&segment.kmMeters()<=Math.max(a,b))return true;
  }catch(RuntimeException ignored){}
  return false;
 }
 /** Require road, state and kilometre in one paragraph. Keep the excerpt for review. */
 public static List<Evidence> inspect(Segment segment,URI source,String document){
  if(!official(source)||document==null||document.length()>2_000_000)return List.of();
  String text=plain(document);var out=new ArrayList<Evidence>();
  for(String paragraph:text.split("\\R")){
   String n=norm(paragraph);
   if(!matchesScope(segment,paragraph))continue;
   String regulator=field(REG,paragraph),operator=field(OP,paragraph);
   if(regulator.isEmpty())regulator=field(REG_PROSE,paragraph);
   if(operator.isEmpty())operator=field(OP_PROSE,paragraph);
   if(regulator.isEmpty()&&operator.isEmpty())continue;
   // An explicit range supplies context; later acts can still supersede it.
   out.add(new Evidence(source,paragraph.strip(),regulator,operator,period(paragraph,segment.date())));
   if(out.size()>=8)break;
  }
  return List.copyOf(out);
 }
 private static String safeTerm(String s){return s.replaceAll("[^\\p{L}\\p{N} /-]"," ").strip();}
 public static Result discover(Segment s,Search search,Read read,int queryBudget,int pageBudget){
  if(queryBudget<1||queryBudget>8||pageBudget<1||pageBudget>16)throw new IllegalArgumentException("Limite inválido");
  String scope=s.road()+" "+s.uf()+" km "+s.km();
  var queries=new ArrayDeque<String>(List.of(
   scope+" fiscalização concessão contrato "+s.date().getYear(),
   s.road()+" "+s.uf()+" delegação rodovia convênio trecho",
   scope+" concessionária tarifa resolução",
   s.road()+" "+s.uf()+" encerramento concessão transferência fiscalização",
   scope+" rodovia poder concedente ato vigência"));
  var seenQueries=new HashSet<String>();var seenPages=new HashSet<URI>();
  var evidence=new ArrayList<Evidence>();var documents=new ArrayList<Hit>();var prices=new ArrayList<PriceHint>();var attempts=new ArrayList<String>();
  int count=0;
  while(!queries.isEmpty()&&count<queryBudget&&seenPages.size()<pageBudget){
   String q=queries.removeFirst();if(!seenQueries.add(q))continue;count++;
   List<Hit> hits;
   try{hits=search.search(q);attempts.add("Busca: "+q+" · "+hits.size()+" resultados");}
   catch(IOException|RuntimeException e){attempts.add("Busca indisponível: "+q);continue;}
   int pagesThisQuery=0;
   for(Hit hit:hits.stream().limit(12).toList()){
    if(seenPages.size()>=pageBudget||pagesThisQuery>=3)break;
    URI u=hit.url();if(!official(u)||!seenPages.add(u))continue;
    pagesThisQuery++;
    try{
     String document=read.read(u);
     var found=inspect(s,u,document);evidence.addAll(found);
     for(String paragraph:plain(document).split("\\R")){
      if(matchesScope(s,paragraph)){
       var price=PRICE.matcher(paragraph);
       while(price.find())prices.add(new PriceHint(u,null,new java.math.BigDecimal(price.group(1).replace(',','.')),paragraph.strip()));
      }
      if(matchesScope(s,paragraph)&&norm(paragraph).matches("(?s).*\\b(tarifa|tarifas|pedagio|pedagios|contrato|resolucao|deliberacao)\\b.*")){
       documents.add(hit);break;
      }
     }
     attempts.add((found.isEmpty()?"Sem prova do trecho: ":"Evidência candidata: ")+u);
     var operators=found.stream().filter(e->!e.operator().isEmpty()&&e.period()!=Period.OUTSIDE_EXPLICIT_RANGE).toList();
     if(operators.size()==1)for(URI operator:operatorLinks(u,document)){
      if(seenPages.size()>=pageBudget)break;
      if(!seenPages.add(operator))continue;
      try{
       String body=read.read(operator);
       for(String paragraph:plain(body).split("\\R"))if(matchesScope(s,paragraph)){
        var price=PRICE.matcher(paragraph);
        while(price.find())prices.add(new PriceHint(operator,u,new java.math.BigDecimal(price.group(1).replace(',','.')),paragraph.strip()));
       }
       attempts.add("Site da concessionária vinculado pela fonte: "+operator+" · "+u);
      }catch(IOException|RuntimeException ex){attempts.add("Site da concessionária indisponível: "+operator);}
     }
     for(var e:found){
      if(!e.regulator().isEmpty()&&e.operator().isEmpty())
       queries.addFirst(scope+" "+safeTerm(e.regulator())+" concessionária contrato");
      if(!e.operator().isEmpty())
       queries.addFirst(scope+" "+safeTerm(e.operator())+" praça pedágio tarifa resolução "+s.date().getYear());
     }
    }catch(IOException|RuntimeException e){attempts.add("Fonte indisponível: "+u);}
   }
  }
  var regulators=new HashSet<String>();
  for(var e:evidence)if(e.period()!=Period.OUTSIDE_EXPLICIT_RANGE&&!e.regulator().isEmpty())regulators.add(norm(e.regulator()));
  boolean usable=evidence.stream().anyMatch(e->e.period()!=Period.OUTSIDE_EXPLICIT_RANGE);
  return new Result(regulators.size()>1?Status.CONFLICT:!usable?Status.UNRESOLVED:Status.CANDIDATES,evidence,documents,prices,attempts);
 }

 /** SearXNG JSON endpoint, configured by the operator. No credentials are embedded in the app. */
 public static final class Searx implements Search {
  private final URI base;
  public Searx(URI base){
   if(!RoutingEndpoint.baseAllowed(base))throw new IllegalArgumentException("Servidor HTTPS ou loopback necessário");
   this.base=base;
  }
  public URI request(String q){
   return URI.create(base.toString().replaceAll("/+$","")+"/search?q="+
    URLEncoder.encode(q,StandardCharsets.UTF_8)+"&format=json&language=pt-BR");
  }
  public List<Hit> search(String q)throws IOException{
   HttpURLConnection c=(HttpURLConnection)request(q).toURL().openConnection();
   c.setInstanceFollowRedirects(false);c.setConnectTimeout(8000);c.setReadTimeout(12000);
   c.setRequestProperty("Accept","application/json");
   try{
    if(c.getResponseCode()!=200)throw new IOException("Busca HTTP "+c.getResponseCode());
    byte[] bytes;
    try(var in=c.getInputStream();var out=new ByteArrayOutputStream()){
     byte[] buf=new byte[8192];int n;
     while((n=in.read(buf))!=-1){if(out.size()+n>1_000_000)throw new IOException("Resposta extensa");out.write(buf,0,n);}
     bytes=out.toByteArray();
    }
    if(bytes.length>1_000_000)throw new IOException("Resposta extensa");
    Object obj=new RoutingClient.Json(new String(bytes,StandardCharsets.UTF_8)).read();
    if(!(obj instanceof Map<?,?> m)||!(m.get("results") instanceof List<?> rows))throw new IOException("JSON sem resultados");
    var hits=new ArrayList<Hit>();
    for(Object row:rows)if(row instanceof Map<?,?> r&&r.get("url") instanceof String url)try{
     URI u=URI.create(url);if(official(u))hits.add(new Hit(u,Objects.toString(r.get("title"),"")));
    }catch(IllegalArgumentException ignored){}
    return List.copyOf(hits);
   }catch(IllegalArgumentException e){throw new IOException("JSON inválido",e);}
   finally{c.disconnect();}
  }
 }
}
