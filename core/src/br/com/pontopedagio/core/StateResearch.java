package br.com.pontopedagio.core;
import java.net.URI;import java.io.*;import java.time.*;import java.util.*;import java.util.regex.*;
/** Public regulator link discovery; candidates are not approved tariff evidence. */
public final class StateResearch{
 private StateResearch(){}
 public interface Transport{String get(URI uri)throws IOException;}
 public record Finding(URI source,List<URI> candidates,String status){public Finding{candidates=List.copyOf(candidates);}}
 static boolean allowed(URI u){
  if(u==null||!"https".equals(u.getScheme())||u.getUserInfo()!=null||u.getPort()!=-1||u.getHost()==null)return false;
  String host=u.getHost().toLowerCase(Locale.ROOT);
  return host.matches("(?:[a-z0-9-]+\\.)*gov\\.br")||host.equals("eprsuldeminas.com.br");
 }
 public static Finding discover(URI seed,String html){
  if(!allowed(seed)||html==null||html.length()>4000000)throw new IllegalArgumentException("Fonte pública inválida");
  var links=new LinkedHashSet<URI>();var m=Pattern.compile("(?is)<a\\b[^>]*?href\\s*=\\s*['\"]([^'\"]+)['\"][^>]*>(.*?)</a\\s*>").matcher(html);
  while(m.find()&&links.size()<40){String label=NationalPlazaCatalog.norm(m.group(2).replaceAll("<[^>]+>"," "));String href=m.group(1).replace("&amp;","&");try{URI u=seed.resolve(href);if(allowed(u)&&(label.matches(".*(tarifa|pedagio|concession|deliberacao|reajuste|rodovia).*")||NationalPlazaCatalog.norm(u.getPath()).matches(".*(tarifa|pedagio|concession|deliberacao|reajuste).*")))links.add(u);}catch(RuntimeException ignored){}}
  return new Finding(seed,new ArrayList<>(links),links.isEmpty()?"Sem links reconhecidos":"Links candidatos; validar vigência e conteúdo");
 }
 public static List<Finding> investigate(String uf,Transport transport){
  var out=new ArrayList<Finding>();for(var lead:ResearchSources.leads(uf)){if(!allowed(lead.url()))continue;try{out.add(discover(lead.url(),transport.get(lead.url())));}catch(IOException|RuntimeException e){out.add(new Finding(lead.url(),List.of(),"Fonte indisponível"));}}
  return List.copyOf(out);
 }
 /** Breadth-first official-page discovery. Bound requests and keep each link attributed to its parent. */
 public static List<Finding> crawl(String uf,Transport transport,int budget){
  if(budget<1||budget>24)throw new IllegalArgumentException("Limite de consultas");
  var queue=new ArrayDeque<URI>();var seen=new HashSet<URI>();var out=new ArrayList<Finding>();
  for(var lead:ResearchSources.leads(uf))if(allowed(lead.url()))queue.add(lead.url());
  while(!queue.isEmpty()&&out.size()<budget){
   var uri=queue.remove();if(!seen.add(uri))continue;
   if(uri.getPath().toLowerCase(Locale.ROOT).endsWith(".pdf"))continue;
   try{var f=discover(uri,transport.get(uri));out.add(f);for(var link:f.candidates())if(!seen.contains(link)&&Objects.equals(uri.getHost(),link.getHost()))queue.add(link);}
   catch(IOException|RuntimeException e){out.add(new Finding(uri,List.of(),"Fonte indisponível"));}
  }
  return List.copyOf(out);
 }
 public static String https(URI uri)throws IOException{
  if(!allowed(uri))throw new IOException("Fonte não permitida");var c=(javax.net.ssl.HttpsURLConnection)uri.toURL().openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(7000);c.setReadTimeout(10000);c.setRequestProperty("User-Agent","PontoPedagio/0.0.56");try{if(c.getResponseCode()!=200)throw new IOException("HTTP "+c.getResponseCode());try(var in=c.getInputStream()){byte[] bytes=in.readNBytes(4000001);if(bytes.length>4000000)throw new IOException("Fonte extensa");return new String(bytes,java.nio.charset.StandardCharsets.UTF_8);}}finally{c.disconnect();}
 }
}
