package br.com.pontopedagio.core;

import java.net.URI;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.regex.*;

/** State regulator publication discovery and narrowly scoped tariff decisions. */
public final class StateTariffReader {
 private StateTariffReader(){}
 public enum State {
  RJ(List.of("https://www.agetransp.rj.gov.br/operadoras/rota116",
   "https://www.agetransp.rj.gov.br/operadoras/vialagos","https://www.agetransp.rj.gov.br/atos-normativos/deliberacoes",
   "https://www.agetransp.rj.gov.br/atos-normativos/deliberacoes?page=2",
   "https://www.agetransp.rj.gov.br/atos-normativos/deliberacoes?page=3",
   "https://www.agetransp.rj.gov.br/atos-normativos/deliberacoes?page=4",
   "https://www.agetransp.rj.gov.br/atos-normativos/deliberacoes?page=5",
   "https://www.agetransp.rj.gov.br/atos-normativos/deliberacoes?page=6",
   "https://www.agetransp.rj.gov.br/atos-normativos/deliberacoes?page=7",
   "https://www.agetransp.rj.gov.br/atos-normativos/deliberacoes?page=8")),
  MG(List.of("https://artemig.mg.gov.br/?s=tarifa+pedagio",
   "https://artemig.mg.gov.br/artemig/consultas-e-audiencias-publicas/",
   "https://artemig.mg.gov.br/?s=deliberacao+tarifaria",
   "https://artemig.mg.gov.br/?s=free+flow")),
  PR(List.of("https://www.agepar.pr.gov.br/Pagina/Rodovias",
   "https://www.agepar.pr.gov.br/Pagina/Leis-e-Atos-3",
   "https://www.der.pr.gov.br/Pagina/Concessoes-Rodoviarias"));
  public final List<String> indexes;
  State(List<String> indexes){this.indexes=indexes;}
 }
 private static String norm(String s){return RegulatoryActReader.normalized(s).replaceAll("\\s+"," ").strip();}
 private static String plain(String s){return HtmlEntities.decode(s.replaceAll("(?is)<(script|style)\\b[^>]*>.*?</\\1>|<[^>]+>"," ")).replaceAll("\\s+"," ").strip();}
 /** Only publication URLs from the responsible regulator, with no redirects or query. */
 public static boolean allowed(URI u){
  if(u==null||!"https".equals(u.getScheme())||u.getHost()==null||u.getUserInfo()!=null||u.getPort()!=-1||
     u.getRawQuery()!=null||u.getFragment()!=null)return false;
  String h=u.getHost().toLowerCase(Locale.ROOT),p=u.getPath();
  return h.equals("www.agetransp.rj.gov.br")&&(p.matches("/atos-normativos/deliberacoes/numero/[1-9][0-9]*/download")||
   p.matches("/operadoras/(rota116|vialagos)"))||
   h.equals("artemig.mg.gov.br")&&p.startsWith("/wp-content/uploads/")&&p.toLowerCase(Locale.ROOT).endsWith(".pdf")||
   h.equals("www.agepar.pr.gov.br")&&p.startsWith("/sites/")&&p.toLowerCase(Locale.ROOT).endsWith(".pdf");
 }
 public record Candidate(URI url,String label){}
 public record Discovery(List<Candidate> candidates,boolean truncated){
  public Discovery{candidates=List.copyOf(candidates);}
 }
 private static boolean mgDetail(URI u){
  return u!=null&&"https".equals(u.getScheme())&&"artemig.mg.gov.br".equals(u.getHost())&&
   u.getPort()==-1&&u.getUserInfo()==null&&u.getQuery()==null&&u.getFragment()==null&&
   u.getPath().matches("/deliberacao-[a-z0-9-]+/");
 }
 /** WordPress search can link to a decision page instead of its PDF. */
 public static List<URI> mgDetails(URI index,String html){
  if(!State.MG.indexes.contains(index.toString())&&!mgDetail(index))return List.of();
  var out=new LinkedHashSet<URI>();
  var m=Pattern.compile("(?is)<a\\b[^>]*?href\\s*=\\s*[\"']([^\"']+)[\"'][^>]*>(.*?)</a>").matcher(html);
  while(m.find()){
   try{
    URI u=index.resolve(HtmlEntities.decode(m.group(1)));
    if(mgDetail(u)&&norm(plain(m.group(2))).contains("deliberacao"))out.add(u);
   }catch(RuntimeException ignored){}
  }
  return out.stream().limit(8).toList();
 }
 /** Official news can announce suspension or reinstatement of a tariff act. */
 public static List<URI> mgNotices(URI index,String html){
  if(!State.MG.indexes.contains(index.toString())||html==null||html.length()>4_000_000)return List.of();
  var out=new LinkedHashSet<URI>();var links=Pattern.compile("(?is)<a\\b[^>]*?href\\s*=\\s*[\\x22']([^\\x22']+)[\\x22'][^>]*>(.*?)</a>").matcher(html);
  while(links.find())try{
   URI u=index.resolve(HtmlEntities.decode(links.group(1)));String label=norm(plain(links.group(2)));
   if(StateTariffControls.allowed("MG",u)&&u.getPath().startsWith("/noticias/")&&
      label.matches(".*(suspens|suspend|restabelec|retomada).*")&&label.contains("tarifa"))out.add(u);
  }catch(RuntimeException ignored){}
  return out.stream().limit(12).toList();
 }
 /** Discover only links explicitly described as tariff-related on official indexes. */
 public static Discovery discover(State state,URI index,String html){
  if(!(state.indexes.contains(index.toString())||state==State.MG&&mgDetail(index))||html==null||html.length()>4_000_000)
   throw new IllegalArgumentException("Índice estadual inválido");
  var found=new LinkedHashMap<URI,Candidate>();
  if(state==State.RJ&&index.getPath().startsWith("/operadoras/")){
   if(allowed(index)&&norm(plain(html)).contains("tarifa maxima homologada para"))
    return new Discovery(List.of(new Candidate(index,"Tabela homologada AGETRANSP")),false);
   return new Discovery(List.of(),false);
  }
  if(state==State.RJ){
   var blocks=Pattern.compile("(?is)id=[\"']modal-legislacao-([0-9]+)[\"'](.*?)(?=id=[\"']modal-legislacao-|\\z)").matcher(html);
   while(blocks.find()){
    String block=blocks.group(2);var desc=Pattern.compile("(?is)<div[^>]*class=[\"']modal-body[\"'][^>]*>(.*?)</div>").matcher(block);
    if(!desc.find())continue;String label=plain(desc.group(1));String n=norm(label);
    if(!n.contains("pedagio")&&!n.contains("tarif")&&!n.contains("via lagos")&&!n.contains("rota 116"))continue;
    URI u=URI.create("https://www.agetransp.rj.gov.br/atos-normativos/deliberacoes/numero/"+blocks.group(1)+"/download");
    if(block.contains(u.toString())&&allowed(u))found.put(u,new Candidate(u,label));
   }
  }else{
   var links=Pattern.compile("(?is)<a\\b[^>]*?href\\s*=\\s*[\"']([^\"']+)[\"'][^>]*>(.*?)</a>").matcher(html);
   while(links.find()){
    try{
     URI u=index.resolve(HtmlEntities.decode(links.group(1)));if(!allowed(u))continue;
     String label=plain(links.group(2));String context=norm(label+" "+u.getPath());
     if(context.matches(".*(pedagio|tarifa|reajuste|deliberacao|homolog).*"))found.putIfAbsent(u,new Candidate(u,label));
    }catch(RuntimeException ignored){}
   }
  }
  return new Discovery(found.values().stream().limit(24).toList(),found.size()>24);
 }
 private static final List<String> MONTHS=List.of("janeiro","fevereiro","marco","abril","maio","junho","julho","agosto","setembro","outubro","novembro","dezembro");
 private static final String DATE="(\\d{1,2}) de (janeiro|fevereiro|marco|abril|maio|junho|julho|agosto|setembro|outubro|novembro|dezembro) de (20\\d{2})";
 private static final Pattern MG_PRICE=Pattern.compile("(?:alterar|reajustar|fixar|estabelecer)[ ,]+[^.;]{0,150}?a tarifa de pedagio para a categoria cat 1[^.;]{0,70}?para r\\$\\s*(\\d{1,4},\\d{2})(?!\\d)");
 private static final Pattern MG_DATE=Pattern.compile("a partir da data-base de reequilibrio contratual,? de "+DATE);
 private static final Pattern MG_PERIOD=Pattern.compile("vigente no periodo de (\\d{2})/(\\d{2})/(20\\d{2}) a (\\d{2})/(\\d{2})/(20\\d{2})");
 private static final Pattern RJ_PRICE=Pattern.compile("autorizar[^.]{0,100}?a cobranca da tarifa basica de pedagio \\(tbp\\) no valor de r\\$\\s*(\\d{1,4},\\d{2})(?!\\d)[^.]{0,100}?a vigorar a partir de "+DATE);
 private static LocalDate date(Matcher m,int offset){return LocalDate.of(Integer.parseInt(m.group(offset+2)),MONTHS.indexOf(m.group(offset+1))+1,Integer.parseInt(m.group(offset)));}
 private static List<TariffRevisionLedger.Revision> lagosTable(URI source,byte[] bytes,Instant observed,NationalTollCatalog.Catalog catalog){
  String html=new String(bytes,java.nio.charset.StandardCharsets.UTF_8),n=norm(plain(html));
  if(!n.contains("tarifa maxima homologada para ccr via lagos")||
     !html.matches("(?s).*href=[\"'](?:https://www\\.agetransp\\.rj\\.gov\\.br)?/atos-normativos/deliberacoes/numero/[1-9][0-9]*/visualizar[\"'].*"))return List.of();
  var dt=Pattern.compile("cobranca praticada a partir de (\\d{2})/(\\d{2})/(20\\d{2})").matcher(n);
  if(!dt.find())return List.of();
  LocalDate from=LocalDate.of(Integer.parseInt(dt.group(3)),Integer.parseInt(dt.group(2)),Integer.parseInt(dt.group(1)));
  if(dt.find())return List.of();
  var tables=Pattern.compile("(?is)<table\\b[^>]*>(.*?)</table>").matcher(html);
  BigDecimal weekday=null,holiday=null;int count=0;
  while(tables.find()){
   String table=tables.group(1),label=norm(plain(table));
   if(!label.contains("dias uteis")||!label.contains("feriados")||!label.contains("tarifa"))continue;
   var rows=Pattern.compile("(?is)<tr\\b[^>]*>(.*?)</tr>").matcher(table);
   while(rows.find()){
    var cells=Pattern.compile("(?is)<td\\b[^>]*>(.*?)</td>").matcher(rows.group(1));var v=new ArrayList<String>();
    while(cells.find())v.add(plain(cells.group(1)));
    if(v.size()!=5||!norm(v.get(0)).startsWith("automovel")||!v.get(2).strip().equals("1"))continue;
    var money=Pattern.compile("^R\\$\\s*(\\d{1,4},\\d{2})$");
    var a=money.matcher(v.get(3));var b=money.matcher(v.get(4));
    if(a.matches()&&b.matches()){
     weekday=new BigDecimal(a.group(1).replace(',','.'));holiday=new BigDecimal(b.group(1).replace(',','.'));count++;
    }
   }
  }
  if(count!=1)return List.of();
  var out=new ArrayList<TariffRevisionLedger.Revision>();String hash=TariffSourceMonitor.digest(bytes);
  for(var t:catalog.tolls()){
   if(!t.uf().equals("RJ")||!Set.of("via_lagos","ccr_via_lagos").contains(NationalPlazaCatalog.norm(t.concession()))||
      !t.road().equals("RJ-124")||t.kmMeters()!=22000||!TollSemantics.confirmedActive(t)||
      TollSemantics.kind(t)!=TollSemantics.Kind.PHYSICAL||t.validFrom()!=null&&from.isBefore(t.validFrom()))continue;
   out.add(new TariffRevisionLedger.Revision(TariffRevisionLedger.Identity.of(t),from,null,weekday,source,hash,observed,holiday));
  }
  return List.copyOf(out);
 }
 private static List<TariffRevisionLedger.Revision> rjTable(URI source,byte[] bytes,Instant observed,NationalTollCatalog.Catalog catalog){
  if(!source.getPath().equals("/operadoras/rota116"))return List.of();
  String html=new String(bytes,java.nio.charset.StandardCharsets.UTF_8),n=norm(plain(html));
  if(!n.contains("tarifa maxima homologada para rota 116")||
     !html.matches("(?s).*href=[\"']https://www\\.agetransp\\.rj\\.gov\\.br/atos-normativos/deliberacoes/numero/[1-9][0-9]*/visualizar[\"'].*"))return List.of();
  var dt=Pattern.compile("cobranca praticada a partir de (\\d{2})/(\\d{2})/(20\\d{2})").matcher(n);
  if(!dt.find())return List.of();
  LocalDate from=LocalDate.of(Integer.parseInt(dt.group(3)),Integer.parseInt(dt.group(2)),Integer.parseInt(dt.group(1)));
  if(dt.find())return List.of();
  var tables=Pattern.compile("(?is)<table\\b[^>]*>(.*?)</table>").matcher(html);
  BigDecimal amount=null;int matches=0;
  while(tables.find()){
   String table=tables.group(1),label=norm(plain(table));
   if(!label.contains("veiculo")||!label.contains("mult. tarifa")||!label.contains("tarifa"))continue;
   var rows=Pattern.compile("(?is)<tr\\b[^>]*>(.*?)</tr>").matcher(table);
   while(rows.find()){
    var cells=Pattern.compile("(?is)<td\\b[^>]*>(.*?)</td>").matcher(rows.group(1));var values=new ArrayList<String>();
    while(cells.find())values.add(plain(cells.group(1)));
    if(values.size()!=4||!norm(values.get(0)).contains("automovel")||!values.get(2).equals("1"))continue;
    var money=Pattern.compile("^R\\$\\s*(\\d{1,4},\\d{2})$").matcher(values.get(3));
    if(money.matches()){amount=new BigDecimal(money.group(1).replace(',','.'));matches++;}
   }
  }
  if(matches!=1)return List.of();
  var out=new ArrayList<TariffRevisionLedger.Revision>();String hash=TariffSourceMonitor.digest(bytes);
  for(var t:catalog.tolls()){
   if(!t.uf().equals("RJ")||!NationalPlazaCatalog.norm(t.concession()).equals("rota_116")||
      !TollSemantics.confirmedActive(t)||TollSemantics.kind(t)!=TollSemantics.Kind.PHYSICAL||
      t.validFrom()!=null&&from.isBefore(t.validFrom())||
      from.equals(t.validFrom())&&t.carTariff()!=null&&amount.compareTo(t.carTariff())!=0&&
      !TariffReconciliation.mayReplaceOperator(t,from,amount,source))continue;
   out.add(new TariffRevisionLedger.Revision(TariffRevisionLedger.Identity.of(t),from,null,amount,source,hash,observed));
  }
  return List.copyOf(out);
 }
 /** Read final decisions only. Category 1 and exact concession are mandatory. */
 public static List<TariffRevisionLedger.Revision> parse(State state,URI source,byte[] bytes,String text,
      Instant observed,NationalTollCatalog.Catalog catalog){
  if(!allowed(source)||bytes.length==0||observed.equals(Instant.EPOCH)||text==null||text.length()>500000)return List.of();
  if(state==State.RJ&&source.getPath().startsWith("/operadoras/")){
   try{return source.getPath().equals("/operadoras/vialagos")?lagosTable(source,bytes,observed,catalog):
    rjTable(source,bytes,observed,catalog);}catch(RuntimeException ex){return List.of();}
  }
  String n=norm(text).replace('–','-').replace('—','-').replaceAll("\\s+"," ");
  if(n.matches("(?s).*(suspender a aplicacao|suspensa a aplicacao|suspensao da aplicacao|suspensao dos efeitos|suspender os efeitos|nao aplicar|revogar|revogada|anular|anulada).*"))return List.of();
  String concession;LocalDate from,through=null;String price;
  try{
   if(state==State.MG&&"artemig.mg.gov.br".equals(source.getHost())&&n.contains("deliberacao artemig")&&
      n.contains("delibera")&&n.contains("rodovias do sul de minas")){
    var p=MG_PRICE.matcher(n);var d=MG_DATE.matcher(n);
    if(!p.find()||!d.find())return List.of();
    // The date and price must belong to the same article.
    int a=n.lastIndexOf("art.",p.start());
    if(a<0||d.start()<a||d.start()>p.end()||p.find()||d.find())return List.of();
    p=MG_PRICE.matcher(n);d=MG_DATE.matcher(n);p.find();d.find();
    concession="epr_sul_de_minas";price=p.group(1);from=date(d,1);
    var period=MG_PERIOD.matcher(n);
    if(period.find()){
     var start=LocalDate.of(Integer.parseInt(period.group(3)),Integer.parseInt(period.group(2)),Integer.parseInt(period.group(1)));
     if(!start.equals(from))return List.of();
     through=LocalDate.of(Integer.parseInt(period.group(6)),Integer.parseInt(period.group(5)),Integer.parseInt(period.group(4)));
     if(through.isBefore(from)||period.find())return List.of();
    }
   }else if(state==State.RJ&&"www.agetransp.rj.gov.br".equals(source.getHost())&&
      n.contains("deliberacao agetransp")&&n.contains("rota 116")&&
      n.matches("(?s).*categoria(?: de veiculos)? 1[^.]{0,120}automovel.*")&&!n.contains("tarifa com adicional")){
    var p=RJ_PRICE.matcher(n);
    if(!p.find()||p.find())return List.of();
    p=RJ_PRICE.matcher(n);p.find();concession="rota_116";price=p.group(1);from=date(p,2);
   }else return List.of();
   var out=new ArrayList<TariffRevisionLedger.Revision>();String hash=TariffSourceMonitor.digest(bytes);
   for(var t:catalog.tolls()){
    if(!t.uf().equals(state.name())||!NationalPlazaCatalog.norm(t.concession()).equals(concession)||
       !TollSemantics.confirmedActive(t)||TollSemantics.kind(t)!=TollSemantics.Kind.PHYSICAL||
       t.validFrom()!=null&&from.isBefore(t.validFrom()))continue;
    var amount=new BigDecimal(price.replace(',','.'));
    if(from.equals(t.validFrom())&&t.carTariff()!=null&&amount.compareTo(t.carTariff())!=0&&
      !TariffReconciliation.mayReplaceOperator(t,from,amount,source))continue;
    out.add(new TariffRevisionLedger.Revision(TariffRevisionLedger.Identity.of(t),from,through,amount,source,hash,observed));
   }
   return List.copyOf(out);
  }catch(RuntimeException ex){return List.of();}
 }
 public record Batch(List<TariffRevisionLedger.Revision> revisions,boolean pending){
  public Batch{revisions=List.copyOf(revisions);}
 }
 /** Conflicting acts for the same plaza and start date must be reviewed together. */
 public static Batch consolidate(Collection<TariffRevisionLedger.Revision> input){
  var selected=new LinkedHashMap<String,TariffRevisionLedger.Revision>();var conflicts=new HashSet<String>();
  for(var r:input){
   String key=r.identity().id()+"|"+r.from();var old=selected.putIfAbsent(key,r);
   if(old!=null&&(!old.identity().equals(r.identity())||old.price().compareTo(r.price())!=0||
      !Objects.equals(old.through(),r.through())))conflicts.add(key);
  }
  conflicts.forEach(selected::remove);
  return new Batch(new ArrayList<>(selected.values()),!conflicts.isEmpty());
 }
}
