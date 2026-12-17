package br.com.pontopedagio.core;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import java.util.regex.*;
/** Discovers links from ANTT pages. Never guesses a concession slug or follows arbitrary URLs. */
public final class SourceDiscovery {
 private SourceDiscovery(){}
 public static final String DIRECTORY="https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes";
 private static final URI ROOT=URI.create(DIRECTORY+"/");
 private static final Pattern ANCHOR=Pattern.compile("(?is)<a\\b([^>]*)>(.*?)</a\\s*>");
 private static final Pattern ATTR=Pattern.compile("(?is)\\b(href|title|alt)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')");
 public enum Kind { CONCESSION, TARIFF, PLAZAS, REVISIONS, CONTRACT, OPERATOR_LINK }
 public enum ContractStatus { ENDED, CADUCITY, UNCONFIRMED }
 public record Link(String label,URI url,Kind kind,URI discoveredFrom,ContractStatus status){}
 public record Page(URI url,Instant fetchedAt,String html){}
 private static String decode(String s){return s.replace("&amp;","&").replace("&nbsp;"," ").replace("&quot;","\"").replace("&#39;","'").replace("&ccedil;","ç").replace("&atilde;","ã");}
 private static String plain(String s){return decode(s.replaceAll("(?is)<[^>]*>"," ")).replaceAll("\\s+"," ").strip();}
 static boolean allowed(URI u){
  if(u==null||!"https".equals(u.getScheme())||!"www.gov.br".equalsIgnoreCase(u.getHost())||u.getPort()!=-1||u.getUserInfo()!=null||u.getRawQuery()!=null||u.getRawFragment()!=null)return false;
  String raw=u.getRawPath();return raw!=null&&raw.equals(u.normalize().getRawPath())&&(raw.equals(ROOT.getPath().substring(0,ROOT.getPath().length()-1))||raw.startsWith(ROOT.getPath()))&&!raw.contains("%")&&!raw.contains("//");
 }
 private static URI resolve(URI base,String href){
  try{URI b=base.toString().endsWith("/")?base:URI.create(base+"/");URI u=b.resolve(decode(href)).normalize();return u;}catch(RuntimeException e){return null;}
 }
 private static String norm(String s){return NationalPlazaCatalog.norm(s).replace('_',' ');}
 private static ContractStatus status(String label){String n=norm(label);return n.contains("contrato encerrado")?ContractStatus.ENDED:n.contains("caducidade declarada")?ContractStatus.CADUCITY:ContractStatus.UNCONFIRMED;}
 private record Anchor(String label,URI uri){}
 private static List<Anchor> anchors(Page p){
  if(!allowed(p.url())||p.html().length()>2_000_000)throw new IllegalArgumentException("Página não autorizada");
  var list=new ArrayList<Anchor>();String clean=p.html().replaceAll("(?is)<!--.*?-->|<script\\b[^>]*>.*?</script\\s*>|<style\\b[^>]*>.*?</style\\s*>","");
  Matcher a=ANCHOR.matcher(clean);while(a.find()){
   String href=null;StringBuilder label=new StringBuilder(plain(a.group(2)));Matcher attrs=ATTR.matcher(a.group(1));
   while(attrs.find()){String key=attrs.group(1).toLowerCase(Locale.ROOT),value=attrs.group(2)!=null?attrs.group(2):attrs.group(3);if(key.equals("href"))href=value;else if(!value.isBlank())label.append(" ").append(decode(value));}
   Matcher nested=ATTR.matcher(a.group(2));while(nested.find())if(nested.group(1).equalsIgnoreCase("alt")||nested.group(1).equalsIgnoreCase("title"))label.append(" ").append(decode(nested.group(2)!=null?nested.group(2):nested.group(3)));
   if(href!=null&&!label.toString().isBlank()){URI u=resolve(p.url(),href);if(u!=null)list.add(new Anchor(label.toString().strip(),u));}
  }return list;
 }
 public static List<Link> concessions(Page directory,String name){
  if(!directory.url().toString().replaceFirst("/$","").equals(DIRECTORY))throw new IllegalArgumentException("Diretório incorreto");
  String query=norm(name);if(query.length()<3)throw new IllegalArgumentException("Informe concessionária");
  var out=new LinkedHashMap<URI,Link>();for(var a:anchors(directory)){
   if(!allowed(a.uri())||!a.uri().getPath().startsWith(ROOT.getPath()))continue;String rest=a.uri().getPath().substring(ROOT.getPath().length()).replaceFirst("/$","");
   if(!rest.matches("[a-zA-Z0-9_-]+"))continue;
   String label=norm(a.label()),compactLabel=label.replace(" ",""),compactQuery=query.replace(" ","");
   boolean tokenMatch=(" "+label+" ").contains(" "+query+" ")||label.equals(query);
   boolean compactMatch=compactQuery.length()>=5&&(compactLabel.contains(compactQuery)||compactQuery.contains(compactLabel));
   if(!tokenMatch&&!compactMatch)continue;
   out.putIfAbsent(a.uri(),new Link(a.label(),a.uri(),Kind.CONCESSION,directory.url(),status(a.label())));
  }return List.copyOf(out.values());
 }
 public static List<Link> sources(Page concession,Link discovered){
  if(discovered.kind()!=Kind.CONCESSION||!discovered.url().equals(concession.url())||!allowed(concession.url()))throw new IllegalArgumentException("Concessão não vinculada");
  String base=concession.url().getPath().replaceFirst("/$","")+"/";
  var out=new LinkedHashMap<URI,Link>();
  for(var a:anchors(concession)){
   String n=norm(a.label());Kind k=null;
   if(allowed(a.uri())&&a.uri().getPath().startsWith(base)){
    if(n.contains("localizacao das pracas de pedagio"))k=Kind.PLAZAS;
    else if(n.contains("tarifas de pedagio"))k=Kind.TARIFF;
    else if(n.contains("revisoes e reajustes"))k=Kind.REVISIONS;
    else if(n.contains("contrato e anexos"))k=Kind.CONTRACT;
   }else if("https".equals(a.uri().getScheme())&&a.uri().getHost()!=null&&a.uri().getUserInfo()==null&&a.uri().getPort()==-1&&(n.equals("site da concessionaria")||n.equals("site oficial da concessionaria")))k=Kind.OPERATOR_LINK;
   if(k!=null)out.putIfAbsent(a.uri(),new Link(a.label(),a.uri(),k,concession.url(),discovered.status()));
  }return List.copyOf(out.values());
 }
 /** Year folders and acts are research candidates, not effective dates. */
 public record HistoryLink(String label,URI url,Integer year,boolean document,URI discoveredFrom){}
 public static List<HistoryLink> history(Page page,Set<Integer> years){
  if(!allowed(page.url()))throw new IllegalArgumentException("Fonte histórica não autorizada");
  String base=page.url().getPath().replaceFirst("/$","")+"/";var out=new LinkedHashMap<URI,HistoryLink>();
  for(var a:anchors(page)){
   if(!allowed(a.uri())||!a.uri().getPath().startsWith(base))continue;
   String label=norm(a.label());String path=a.uri().getPath();String tail=path.substring(base.length()).replaceFirst("/$","");
   if(tail.matches("[0-9]{4}")&&label.equals(tail)){int year=Integer.parseInt(tail);if(years.contains(year))out.putIfAbsent(a.uri(),new HistoryLink(a.label(),a.uri(),year,false,page.url()));}
   else if(path.toLowerCase(Locale.ROOT).endsWith(".pdf")&&(label.contains("decisao")||label.contains("deliberacao")||label.contains("resolucao")||label.contains("nota tecnica")))out.putIfAbsent(a.uri(),new HistoryLink(a.label(),a.uri(),null,true,page.url()));
  }
  return List.copyOf(out.values());
 }
 public static Page fetchRevisions(Link link)throws IOException{if(link.kind()!=Kind.REVISIONS||!allowed(link.discoveredFrom())||!allowed(link.url())||!link.url().getPath().startsWith(link.discoveredFrom().getPath().replaceFirst("/$","")+"/"))throw new IllegalArgumentException("Fonte histórica não vinculada");return fetch(link.url());}
 public static Page fetchHistoryYear(HistoryLink link)throws IOException{if(link.document()||link.year()==null||!allowed(link.discoveredFrom())||!allowed(link.url())||!link.url().getPath().startsWith(link.discoveredFrom().getPath().replaceFirst("/$","")+"/"))throw new IllegalArgumentException("Pasta histórica não vinculada");return fetch(link.url());}
 static boolean historyDocumentLink(HistoryLink l){return l.document()&&allowed(l.url())&&allowed(l.discoveredFrom())&&l.url().getPath().startsWith(l.discoveredFrom().getPath().replaceFirst("/$","")+"/")&&l.url().getPath().toLowerCase(Locale.ROOT).endsWith(".pdf");}
 public static byte[] fetchHistoryDocument(HistoryLink link)throws IOException{
  if(!historyDocumentLink(link))throw new IllegalArgumentException("Documento não vinculado");
  var c=(javax.net.ssl.HttpsURLConnection)link.url().toURL().openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(10000);c.setRequestProperty("Accept","application/pdf");
  try{if(c.getResponseCode()!=200)throw new IOException("Documento indisponível");
   try(var in=c.getInputStream();var out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;long start=System.nanoTime();while((n=in.read(b))!=-1){if(out.size()+n>8_000_000||System.nanoTime()-start>30_000_000_000L)throw new IOException("Limite de documento");out.write(b,0,n);}byte[] bytes=out.toByteArray();if(bytes.length<5||!new String(bytes,0,5,StandardCharsets.US_ASCII).equals("%PDF-"))throw new IOException("Formato inválido");return bytes;}
  }finally{c.disconnect();}
 }
 public static Page fetchDirectory()throws IOException{return fetch(URI.create(DIRECTORY));}
 public static Page fetchConcession(Link link)throws IOException{if(link.kind()!=Kind.CONCESSION||!link.discoveredFrom().toString().replaceFirst("/$","").equals(DIRECTORY))throw new IllegalArgumentException("Link não vinculado");return fetch(link.url());}
 public static Page fetchTariff(Link link)throws IOException{if(!tariffLink(link))throw new IllegalArgumentException("Fonte tarifária não vinculada");return fetch(link.url());}
 static boolean tariffLink(Link link){return link.kind()==Kind.TARIFF&&allowed(link.url())&&allowed(link.discoveredFrom())&&link.url().getPath().startsWith(link.discoveredFrom().getPath().replaceFirst("/$","")+"/");}
 private static Page fetch(URI uri)throws IOException{
  if(!allowed(uri))throw new IllegalArgumentException("Fonte não autorizada");
  var c=(javax.net.ssl.HttpsURLConnection)uri.toURL().openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(10000);c.setRequestProperty("Accept","text/html");c.setRequestProperty("User-Agent","PontoPedagio/0.0.23");
  try{if(c.getResponseCode()!=200)throw new IOException("Fonte indisponível: HTTP "+c.getResponseCode());try(var in=c.getInputStream();var out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>2_000_000)throw new IOException("Página extensa");out.write(b,0,n);}return new Page(uri,Instant.now(),new String(out.toByteArray(),StandardCharsets.UTF_8));}}finally{c.disconnect();}
 }
}
