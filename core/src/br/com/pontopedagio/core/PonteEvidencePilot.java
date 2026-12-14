package br.com.pontopedagio.core;
import java.time.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.regex.*;

/** A deliberately narrow, reviewed source adapter. No inference from amount alone.
 *  The review window is one calendar day (not an asserted contractual expiry).
 *  A changed source, other date, category, plaza or direction stays pending. */
public final class PonteEvidencePilot {
 private PonteEvidencePilot(){}
 public static final String BASE=SourceDiscovery.DIRECTORY+"/ecoponte";
 public static final String REGULATOR=BASE+"/tarifas-de-pedagio";
 public static final String GEOGRAPHY=BASE+"/localizacao-das-pracas-de-pedagio";
 public static final String OPERATOR="https://www.ecoviasponte.com.br/noticias/releases/tarifa-de-pedagio-da-ecovias-ponte-tera-reajuste-a-partir-de-2-de-dezembro-267098";
 public static final String HISTORY=BASE+"/revisoes-e-reajustes/2026";
 public static final LocalDate REVIEW_DAY=LocalDate.of(2026,12,3);
 public static final String CATEGORY="Passeio (2 eixos)";
 public interface Transport{String get(String url)throws IOException;}
 public static final class Proposal{
  private final Intake owner; private final long revision; private final Map<String,StatementAudit.Geography> geography; private final List<Pesquisador.Evidence> evidence; private final long cents;
  private Proposal(Intake owner,long revision,Map<String,StatementAudit.Geography> geography,List<Pesquisador.Evidence> evidence,long cents){this.owner=owner;this.revision=revision;this.geography=Map.copyOf(geography);this.evidence=List.copyOf(evidence);this.cents=cents;}
  public long cents(){return cents;}
 }
 private static final Cartografo.Plaza PLAZA=new Cartografo.Plaza("antt.ecoponte.p1","Niterói-1","BR-101","RJ","Niterói",322230,"Ecovias Ponte",Cartografo.Kind.CABINE,Cartografo.Charge.DECRESCENTE,GEOGRAPHY);
 private static final Cartografo.Crossing CROSSING=new Cartografo.Crossing(PLAZA,Cartografo.Direction.DECRESCENTE,0,Duration.ZERO);
 static String plain(String html){
  if(html==null||html.length()>2_000_000)throw new IllegalArgumentException("Página inválida");
  return HtmlEntities.decode(html.replaceAll("(?is)<!--.*?-->|<script\\b[^>]*>.*?</script\\s*>|<style\\b[^>]*>.*?</style\\s*>","").replaceAll("(?is)<[^>]*>"," ")).replace("&nbsp;"," ").replace("&#160;"," ").replace("&#xa0;"," ").replace('\u00a0',' ').replaceAll("\\s+"," ").strip();
 }
 static String digest(String s){try{var b=MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));StringBuilder out=new StringBuilder();for(byte v:b)out.append(String.format(Locale.ROOT,"%02x",v&255));return out.toString();}catch(Exception e){throw new IllegalStateException(e);}}
 private static boolean eligible(Extractor.Transaction t){
  if(t.kind()!=Extractor.Kind.PASSAGE||!t.time().toLocalDate().equals(REVIEW_DAY))return false;
  String d=t.description();var h=StatementGeography.hints(d);
  if(StatementGeography.conflictingLabels(d)||!h.roads().equals(Set.of("BR-101"))||!h.states().equals(Set.of("RJ"))||!h.meters().equals(Set.of(322230))||!StatementGeography.phrase(d,"Niterói"))return false;
  String dir=StatementGeography.explicit(d,"sentido"),city=StatementGeography.explicit(d,"municipio"),concession=StatementGeography.explicit(d,"concessionaria"),name=StatementGeography.explicit(d,"praca(?: de pedagio)?");
  return (dir.isEmpty()||dir.equals("decrescente")||dir.equals("rio niteroi"))&&(city.isEmpty()||city.equals("niteroi"))&&(concession.isEmpty()||concession.equals("ecovias ponte"))&&(name.isEmpty()||name.equals("niteroi")||name.equals("niteroi 1")||name.equals("p1"));
 }
 public static boolean supports(Intake i){return CATEGORY.equals(i.value(Nexus.Field.CATEGORY))&&StatementGeography.phrase(i.value(Nexus.Field.ORIGIN),"Rio de Janeiro")&&StatementGeography.phrase(i.value(Nexus.Field.DESTINATION),"Niterói")&&!i.selectedPassages().isEmpty()&&i.selectedPassages().size()==1&&i.selectedPassages().stream().allMatch(c->eligible(c.transaction()));}
 public static Optional<Proposal> research(Intake i,Transport transport)throws IOException{
  if(!supports(i))return Optional.empty();
  long revision=i.revision();var t=i.selectedPassages().get(0).transaction();
  var ev=verify(transport.get(REGULATOR),transport.get(GEOGRAPHY),transport.get(OPERATOR),transport.get(HISTORY));
  if(ev.isEmpty())return Optional.empty();
  var proposal=new Proposal(i,revision,Map.of(t.id(),new StatementAudit.Geography(CROSSING,"Localização ANTT revisada; sentido e cobertura exigem confirmação do motorista",true)),ev,ev.get(0).cents());
  return i.revision()==revision?Optional.of(proposal):Optional.empty();
 }
 public static String diagnostic(String reg,String geo,String op,String history){
  if(!plain(reg).contains("Atualizado em 03/12/2026"))return "data de revisão ANTT ausente";
  if(!plain(history).matches("(?is).*DECISAO_SUROD_N__1\\.988__DE_23_DE_NOVEMBRO_DE_2026\\.pdf.*"))return "índice de ato ANTT incompatível";
  var rows=AnttTableReader.parseRaw(reg,Instant.now());
  if(rows.candidates().size()!=1||rows.candidates().get(0).plazaNumber()!=1)return "tabela ANTT incompatível: "+rows.warnings();
  if(!plain(geo).matches("(?is).*NITER[ÓO][ÍI]-1\\s+BR-101\\s+RJ\\s+322,23(?:0)?\\s+Niter[óo]i\\s+Principal\\s+Decrescente\\s+-22,877944\\s+-43,115734.*"))return "localização ANTT incompatível";
  if(!plain(op).matches("(?is).*zero hora de 2 de dezembro de 2026.*Decis[aã]o SUROD n[º°o]?\\s*1[.]?988/2026.*"))return "data/ato da concessionária incompatível";
  return verify(reg,geo,op,history).isEmpty()?"categoria/valor da concessionária ou divergência tarifária":"validado";
 }
 static List<Pesquisador.Evidence> verify(String reg,String geo,String op,String history){
  // Date binding is narrow and explicitly reviewed for the one day.
  if(!plain(reg).contains("Atualizado em 03/12/2026")||!plain(history).matches("(?is).*DECISAO_SUROD_N__1\\.988__DE_23_DE_NOVEMBRO_DE_2026\\.pdf.*"))return List.of();
  var rows=AnttTableReader.parseRaw(reg,Instant.now()).candidates();
  if(rows.size()!=1||rows.get(0).plazaNumber()!=1)return List.of();
  long cents=rows.get(0).cents();
  if(!plain(geo).matches("(?is).*NITER[ÓO][ÍI]-1\\s+BR-101\\s+RJ\\s+322,23(?:0)?\\s+Niter[óo]i\\s+Principal\\s+Decrescente\\s+-22,877944\\s+-43,115734.*"))return List.of();
  String text=plain(op);
  if(!text.matches("(?is).*zero hora de 2 de dezembro de 2026.*Decis[aã]o SUROD n[º°o]?\\s*1[.]?988/2026.*"))return List.of();
  var m=Pattern.compile("(?iu)\\b1\\s+Autom[oó]vel,?\\s+caminhonete\\s+e\\s+furg[aã]o\\s+(?:R\\$\\s*)?(\\d{1,5}),(\\d{2})\\b").matcher(text);
  if(!m.find())return List.of();
  long operator=Long.parseLong(m.group(1))*100+Long.parseLong(m.group(2));
  if(m.find()||operator!=cents||cents!=690)return List.of(); // reviewed amount, changed document stays pending
  String scope="Janela de revisão: 03/12/2026; decisão SUROD 1988/2026; vigência anunciada em 02/12/2026.";
  return List.of(new Pesquisador.Evidence(PLAZA.id(),PLAZA.concession(),CATEGORY,CROSSING.direction(),REVIEW_DAY,REVIEW_DAY.plusDays(1),cents,Pesquisador.Authority.REGULATOR,REGULATOR,scope+" SHA-256 tabela "+rows.get(0).tableHash()+"; localização "+GEOGRAPHY+" SHA-256 "+digest(geo)+"; índice de atos "+HISTORY+" SHA-256 "+digest(history),true,false),
   new Pesquisador.Evidence(PLAZA.id(),PLAZA.concession(),CATEGORY,CROSSING.direction(),REVIEW_DAY,REVIEW_DAY.plusDays(1),operator,Pesquisador.Authority.CONCESSIONAIRE,OPERATOR,scope+" SHA-256 "+digest(op),true,false));
 }
 public static boolean confirm(Intake i,Proposal p,boolean driverConfirmed,boolean online){
  if(!driverConfirmed||!online||p==null||p.owner!=i||i.revision()!=p.revision||!supports(i))return false;
  return i.acceptAudit(p.revision,p.geography,p.evidence,true);
 }
 public static String https(String url)throws IOException{
  if(!Set.of(REGULATOR,GEOGRAPHY,OPERATOR,HISTORY).contains(url))throw new IOException("Fonte não autorizada");
  var c=(javax.net.ssl.HttpsURLConnection)URI.create(url).toURL().openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(10000);c.setRequestProperty("User-Agent","PontoPedagio/0.0.68");
  try{if(c.getResponseCode()!=200)throw new IOException("Fonte indisponível: "+c.getResponseCode());try(var in=c.getInputStream();var out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;long start=System.nanoTime();while((n=in.read(b))!=-1){if(out.size()+n>2_000_000||System.nanoTime()-start>30_000_000_000L)throw new IOException("Limite da fonte");out.write(b,0,n);}return out.toString(StandardCharsets.UTF_8.name());}}finally{c.disconnect();}
 }
}
