package br.com.pontopedagio.core;

import java.io.*;
import java.net.*;
import java.nio.*;
import java.nio.charset.*;
import java.security.MessageDigest;
import java.time.*;
import java.util.*;
import java.util.regex.*;
import javax.net.ssl.HttpsURLConnection;

/** Reads the official ANTT legislation text when a linked decision is an image-only PDF. */
public final class AnttLegislation {
 private AnttLegislation(){}
 private static final String ENDPOINT="https://anttlegis.antt.gov.br/action/ActionDatalegis.php";
 private static final Pattern FILE=Pattern.compile("(?i)(decisao|deliberacao|resolucao)[_ -]*(?:surod[_ -]*)?0*([0-9]{1,6})(?:[^0-9]|$)");
 private static final Pattern YEAR=Pattern.compile("/(20[0-9]{2})/");
 private static final Pattern EFFECT=Pattern.compile("(?:esta|essa) (?:decisao|deliberacao|resolucao) entra em vigor (?:a zero hora do dia |no dia |em |a partir de )?(\\d{2})/(\\d{2})/(\\d{4})(?!\\d)");
 private static final Map<String,List<String>> NAMES=Map.of(
  "ccr-rio-sp",List.of("sistema rodoviario rio - sao paulo","riosp"),
  "via-cristais",List.of("via cristais"),
  "ecoriominas",List.of("sistema rodoviario rio minas","ecovias rio minas"),
  "autopista-fluminense",List.of("autopista fluminense","arteris fluminense"),
  "ecoponte",List.of("ecoponte","ecovias ponte"));
 private record Key(String type,int number,int year){}
 public record Result(URI document,URI source,LocalDate effective,String hash,Instant observed,List<RegulatoryActReader.Row> rows){
  public Result{rows=List.copyOf(rows);}
 }
 private static Key key(SourceDiscovery.HistoryLink doc){
  if(!SourceDiscovery.historyDocumentLink(doc))return null;
  String path=RegulatoryActReader.normalized(doc.url().getPath());
  var f=FILE.matcher(path.substring(path.lastIndexOf('/')+1));var y=YEAR.matcher(path);
  if(!f.find()||!y.find())return null;
  try{return new Key(f.group(1),Integer.parseInt(f.group(2)),Integer.parseInt(y.group(1)));}catch(NumberFormatException e){return null;}
 }
 private static String typeCode(String type){return switch(type){case "decisao"->"DCS";case "deliberacao"->"DLB";case "resolucao"->"RES";default->throw new IllegalArgumentException();};}
 private static String org(Key key){return key.type().equals("decisao")?"SUROD/ANTT/MT":"DG/ANTT/MT";}
 private static URI uri(Key key){
  return URI.create(ENDPOINT+"?acao=abrirTextoAto&cod_menu=8561&cod_modulo=161&link=S&numeroAto="+
   String.format(Locale.ROOT,"%08d",key.number())+"&orgao="+org(key).replace("/","%2F")+
   "&seqAto=000&tipo="+typeCode(key.type())+"&valorAno="+key.year());
 }
 static boolean allowed(URI source){
  if(source==null||!"https".equals(source.getScheme())||!"anttlegis.antt.gov.br".equalsIgnoreCase(source.getHost())||
   source.getPort()!=-1||source.getUserInfo()!=null||source.getFragment()!=null||
   !"/action/ActionDatalegis.php".equals(source.getPath())||source.getRawQuery()==null)return false;
  var q=source.getRawQuery();
  return q.matches("acao=abrirTextoAto&cod_menu=8561&cod_modulo=161&link=S&numeroAto=[0-9]{8}&orgao=(?:SUROD|DG)%2FANTT%2FMT&seqAto=000&tipo=(?:DCS|DLB|RES)&valorAno=20[0-9]{2}");
 }
 private static String decode(byte[] bytes){
  try{return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();}
  catch(CharacterCodingException e){return new String(bytes,StandardCharsets.ISO_8859_1);}
 }
 public static Optional<Result> parse(TariffRevisionLedger.Policy policy,SourceDiscovery.HistoryLink doc,
                                      URI source,byte[] bytes,Instant observed){
  Key k=key(doc);if(k==null||!uri(k).equals(source)||bytes.length==0||bytes.length>2_000_000)return Optional.empty();
  String html=decode(bytes).replaceAll("(?is)<!--.*?-->|<script\\b[^>]*>.*?</script\\s*>|<style\\b[^>]*>.*?</style\\s*>","");
  var title=Pattern.compile("(?is)<title[^>]*>(.*?)</title>").matcher(html);if(!title.find())return Optional.empty();
  String heading=RegulatoryActReader.normalized(HtmlEntities.decode(title.group(1))).replaceAll("\\s+"," ");
  var titleKey=Pattern.compile("^"+k.type()+"\\s+(?:surod\\s+|antt\\s+)?n[º°o.]?\\s*([0-9.]+),.*\\b"+k.year()+"\\b").matcher(heading);
  if(!titleKey.find()||!titleKey.group(1).replace(".","").equals(Integer.toString(k.number())))return Optional.empty();
  String plain=RegulatoryActReader.normalized(HtmlEntities.decode(html.replaceAll("(?is)<[^>]*>"," "))).replaceAll("\\s+"," ");
  String root=policy.concessionRoot().getPath();String slug=root.substring(root.lastIndexOf('/')+1);
  if(NAMES.getOrDefault(slug,List.of()).stream().noneMatch(plain::contains))return Optional.empty();
  var dates=new TreeSet<LocalDate>();var m=EFFECT.matcher(plain);
  while(m.find())try{dates.add(LocalDate.of(Integer.parseInt(m.group(3)),Integer.parseInt(m.group(2)),Integer.parseInt(m.group(1))));}
   catch(DateTimeException e){return Optional.empty();}
  if(dates.size()!=1)return Optional.empty();
  var table=AnttTableReader.parseRaw(html,observed).candidates();
  if(table.isEmpty()||table.stream().map(AnttTableReader.RawCandidate::tableNumber).distinct().count()!=1)return Optional.empty();
  var rows=table.stream().map(r->new RegulatoryActReader.Row(r.plazaNumber(),r.cents(),r.rawCell())).toList();
  return Optional.of(new Result(doc.url(),source,dates.first(),TariffSourceMonitor.digest(bytes),observed,rows));
 }
 public static Optional<Result> fetch(TariffRevisionLedger.Policy policy,SourceDiscovery.HistoryLink doc)throws IOException{
  Key k=key(doc);if(k==null)return Optional.empty();URI source=uri(k);
  var c=(HttpsURLConnection)source.toURL().openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(15000);
  c.setRequestProperty("User-Agent","PontoRota-TariffWatch/1.0");
  try{
   if(c.getResponseCode()!=200)return Optional.empty();
   try(var in=c.getInputStream();var out=new ByteArrayOutputStream()){
    byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>2_000_000)throw new IOException("Ato extenso");out.write(b,0,n);}
    return parse(policy,doc,source,out.toByteArray(),Instant.now());
   }
  }finally{c.disconnect();}
 }
}
