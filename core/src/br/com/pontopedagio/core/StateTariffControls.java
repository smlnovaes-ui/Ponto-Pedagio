package br.com.pontopedagio.core;

import java.net.URI;
import java.time.*;
import java.util.*;
import java.util.regex.*;

/** Official suspension notices override tariff evidence until a reviewed release. */
public final class StateTariffControls {
 private StateTariffControls(){}
 public static final URI MG_NOTICE=URI.create("https://artemig.mg.gov.br/noticias/governo-de-minas-cumpre-determinacao-do-tce-mg-sobre-reajuste-das-tarifas-de-pedagio-do-lote-2/");
 public record Hold(String uf,String concession,int act,int year,LocalDate from,URI source,Instant observed,LocalDate through){
  public Hold(String uf,String concession,int act,int year,LocalDate from,URI source,Instant observed){
   this(uf,concession,act,year,from,source,observed,null);
  }
  public Hold{
   if(!Set.of("SP","MG","RJ").contains(uf)||concession.isBlank()||act<1||year<2000||year>2100||
      from==null||observed==null||through!=null&&through.isBefore(from)||!allowed(uf,source))throw new IllegalArgumentException("Suspensão inválida");
  }
 }
 public static boolean allowed(String uf,URI u){
  if(u==null||!"https".equals(u.getScheme())||u.getPort()!=-1||u.getUserInfo()!=null||u.getRawQuery()!=null||u.getFragment()!=null)return false;
  String host=u.getHost(),p=u.getPath();if(host==null)return false;
  return switch(uf){
   case "MG" -> host.equals("artemig.mg.gov.br")&&(p.startsWith("/noticias/")||p.startsWith("/wp-content/uploads/"));
   case "RJ" -> host.equals("www.agetransp.rj.gov.br")&&p.matches("/atos-normativos/deliberacoes/numero/[1-9][0-9]*/download");
   case "SP" -> ArtespPublicationReader.allowed(u);
   default -> false;
  };
 }
 private static final List<String> MONTHS=List.of("janeiro","fevereiro","marco","abril","maio","junho","julho","agosto","setembro","outubro","novembro","dezembro");
 private static String norm(String s){return RegulatoryActReader.normalized(HtmlEntities.decode(s.replaceAll("(?is)<(script|style)\\b[^>]*>.*?</\\1>|<[^>]+>"," "))).replaceAll("\\s+"," ").strip();}
 /** A notice must explicitly name the concession, the act and suspension. */
 public static Optional<Hold> parse(String uf,URI source,String body,Instant observed){
  if(!allowed(uf,source)||body==null||body.length()>4_000_000||observed==null||observed.equals(Instant.EPOCH))return Optional.empty();
  String n=norm(body);
  var act=Pattern.compile("suspensao dos efeitos da deliberacao (?:artemig|agetransp(?:/cd)?|artesp) n[º°o.]?\\s*(\\d{1,5})/(20\\d{2})").matcher(n);
  if(!act.find())return Optional.empty();
  String concession;
  if(uf.equals("MG")&&n.contains("epr sul de minas"))concession="epr_sul_de_minas";
  else if(uf.equals("RJ")&&n.contains("rota 116"))concession="rota_116";
  else if(uf.equals("RJ")&&n.contains("via lagos"))concession="via_lagos";
  else if(uf.equals("SP")){
   var matches=new ArrayList<String>();String words=" "+NationalPlazaCatalog.norm(n).replace('_',' ')+" ";
   for(String alias:List.of("autoban","intervias","colinas","cart","spvias","tiete","imigrantes","leste","oeste","spmar","tamoios","renovias","rota das bandeiras","viapaulista","viarondon"))
    if(words.contains(" "+alias+" "))matches.add(alias.replace(' ','_'));
   if(matches.size()!=1)return Optional.empty();concession=matches.get(0);
  }else return Optional.empty();
  // If the notice has no explicit notification date, block all dates conservatively.
  LocalDate from=LocalDate.MIN;
  var date=Pattern.compile("notificadas?,? em (\\d{1,2}) de ([a-z]+) de (20\\d{2})").matcher(n);
  try{
   if(date.find()&&MONTHS.contains(date.group(2)))
    from=LocalDate.of(Integer.parseInt(date.group(3)),MONTHS.indexOf(date.group(2))+1,Integer.parseInt(date.group(1)));
   return Optional.of(new Hold(uf,concession,Integer.parseInt(act.group(1)),Integer.parseInt(act.group(2)),from,source,observed));
  }catch(RuntimeException ex){return Optional.empty();}
 }
 public record Release(String uf,String concession,int act,int year,LocalDate effective,URI source,Instant observed){
  public Release{
   if(!Set.of("SP","MG","RJ").contains(uf)||concession.isBlank()||act<1||year<2000||year>2100||
      effective==null||observed==null||!allowed(uf,source))throw new IllegalArgumentException("Restabelecimento inválido");
  }
 }
 /** Release requires an explicit act reference and effective date. */
 public static Optional<Release> release(String uf,URI source,String body,Instant observed){
  if(!allowed(uf,source)||body==null||body.length()>4_000_000||observed==null)return Optional.empty();
  String n=norm(body);
  var act=Pattern.compile("restabelec(?:e|em) (?:os )?efeitos da deliberacao (?:artemig|agetransp(?:/cd)?|artesp) n[º°o.]?\\s*(\\d{1,5})/(20\\d{2})").matcher(n);
  var date=Pattern.compile("a partir de (\\d{1,2}) de ([a-z]+) de (20\\d{2})").matcher(n);
  if(!act.find()||!date.find())return Optional.empty();
  int number=Integer.parseInt(act.group(1)),year=Integer.parseInt(act.group(2));
  LocalDate effective;
  try{effective=LocalDate.of(Integer.parseInt(date.group(3)),MONTHS.indexOf(date.group(2))+1,Integer.parseInt(date.group(1)));}
  catch(RuntimeException ex){return Optional.empty();}
  if(act.find()||date.find())return Optional.empty();
  // Reuse the same strict concession identification used for suspension notices.
  String synthetic="suspensao dos efeitos da deliberacao "+(uf.equals("MG")?"artemig":uf.equals("RJ")?"agetransp":"artesp")+
   " n "+number+"/"+year+" "+n;
  var identified=parse(uf,source,synthetic,observed);
  if(identified.isEmpty())return Optional.empty();
  return Optional.of(new Release(uf,identified.get().concession(),number,year,effective,source,observed));
 }
 public static Hold close(Hold h,Release r){
  if(!h.uf().equals(r.uf())||!h.concession().equals(r.concession())||h.act()!=r.act()||h.year()!=r.year()||
     !r.effective().isAfter(h.from()))return h;
  return new Hold(h.uf(),h.concession(),h.act(),h.year(),h.from(),h.source(),h.observed(),r.effective().minusDays(1));
 }
 public static String encodeRelease(Release r){
  return String.join("|",r.uf(),r.concession(),Integer.toString(r.act()),Integer.toString(r.year()),r.effective().toString(),r.source().toString(),r.observed().toString());
 }
 public static Release decodeRelease(String s){
  var a=s.split("\\|",-1);if(a.length!=7)throw new IllegalArgumentException("Restabelecimento inválido");
  return new Release(a[0],a[1],Integer.parseInt(a[2]),Integer.parseInt(a[3]),LocalDate.parse(a[4]),URI.create(a[5]),Instant.parse(a[6]));
 }
 public static NationalTollCatalog.Catalog apply(NationalTollCatalog.Catalog catalog,Collection<Hold> holds){
  var rows=new ArrayList<NationalTollCatalog.Toll>();
  for(var t:catalog.tolls()){
   final var row=t;
   var hold=holds.stream().filter(h->h.uf().equals(row.uf())&&matches(h,row))
    .sorted(Comparator.comparing(Hold::from)).toList();
   if(!hold.isEmpty()){
    t=new NationalTollCatalog.Toll(t.id(),t.name(),t.concession(),t.road(),t.uf(),t.municipality(),t.kmMeters(),
     t.latitude(),t.longitude(),t.regulator(),t.direction(),t.type(),t.status(),t.tariffs(),t.validFrom(),t.validTo(),
     t.sourceKind(),t.sourceUrl(),t.retrievedAt(),t.revisions(),hold);
   }
   rows.add(t);
  }
  return new NationalTollCatalog.Catalog(rows,catalog.retrievedAt(),catalog.rejected(),catalog.coveredUfs());
 }
 private static boolean matches(Hold h,NationalTollCatalog.Toll t){
  String n=NationalPlazaCatalog.norm(t.concession());
  if(h.uf().equals("SP"))return ("_"+n+"_").contains("_"+h.concession()+"_");
  return n.equals(h.concession())||(h.concession().equals("via_lagos")&&n.equals("ccr_via_lagos"));
 }
 /** Reviewed notice published by ARTEMIG. Keep the hold until an explicit release is reviewed. */
 public static Hold knownMinasHold(Instant observed){
  return new Hold("MG","epr_sul_de_minas",41,2026,LocalDate.of(2026,10,7),MG_NOTICE,observed);
 }
 public static String encode(Hold h){
  return String.join("|",h.uf(),h.concession(),Integer.toString(h.act()),Integer.toString(h.year()),
   h.from().toString(),h.source().toString(),h.observed().toString());
 }
 public static Hold decode(String s){
  var a=s.split("\\|",-1);if(a.length!=7)throw new IllegalArgumentException("Suspensão inválida");
  return new Hold(a[0],a[1],Integer.parseInt(a[2]),Integer.parseInt(a[3]),LocalDate.parse(a[4]),URI.create(a[5]),Instant.parse(a[6]));
 }
}
