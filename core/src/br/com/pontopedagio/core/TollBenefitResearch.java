package br.com.pontopedagio.core;

import java.io.IOException;
import java.net.URI;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.*;
import java.util.regex.*;

/** Discovers tariff benefits separately from the full-price passage calculation. */
public final class TollBenefitResearch {
 private TollBenefitResearch(){}
 public enum Kind { DBT, DUF, NO_DUF, EXEMPTION }
 public record Benefit(Kind kind,String scope,String conditions,Integer percent,URI source,LocalDate observed,boolean reviewed){
  public Benefit{Objects.requireNonNull(kind);Objects.requireNonNull(scope);Objects.requireNonNull(conditions);
   Objects.requireNonNull(source);Objects.requireNonNull(observed);
   if(percent!=null&&(percent<0||percent>100))throw new IllegalArgumentException("Percentual inválido");}
 }
 public record Result(List<Benefit> benefits,List<String> attempts){
  public Result{benefits=List.copyOf(benefits);attempts=List.copyOf(attempts);}
 }
 private static final URI MINAS_BENEFITS=URI.create("https://www.ecoviasriominas.com.br/servicos/beneficios-tarifarios");
 private static final URI MINAS_EXEMPT=URI.create("https://www.ecoviasriominas.com.br/noticias/releases/ecoriominas-distribui-tags-na-praca-de-pedagio-em-viuva-graca-acesso-235395");
 private static final URI MINAS_UPDATE=URI.create("https://www.ecoviasriominas.com.br/noticias/releases/ecovias-rio-minas-esclarece-informacoes-sobre-a-isencao-de-pedagio-em-seropedica-267428");
 private static final URI MINAS_CONTRACT=URI.create("https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/br-116-101-sp-rj/arquivos-para-download/esclarecimentos/ata-de-respostas-aos-pedidos-de-esclarecimentos_-edital-no-03-2021.pdf#page=30");
 private static final LocalDate REVIEWED=LocalDate.of(2026,12,20);
 private static String norm(String s){return Normalizer.normalize(s==null?"":s,Normalizer.Form.NFD)
  .replaceAll("\\p{M}","").toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9%]+"," ").strip().replaceAll("\\s+"," ");}
 private static boolean word(String s,String term){return !norm(term).isBlank()&&(" "+norm(s)+" ").contains(" "+norm(term)+" ");}
 private static boolean minas(NationalTollCatalog.Toll t){
  return Set.of("ecovias rio minas","ecoriominas","eco rio minas").contains(norm(t.concession()))&&t.road().equals("BR-116")&&t.uf().equals("RJ");
 }
 private static boolean viu(NationalTollCatalog.Toll t){
  return minas(t)&&(OfficialBlockingPlazas.main(t)||OfficialBlockingPlazas.blocking(t));
 }
 /** Reviewed source references available offline. No personal eligibility is inferred. */
 public static List<Benefit> reviewed(NationalTollCatalog.Toll t){
  if(!viu(t))return List.of();
  var list=new ArrayList<Benefit>();
  list.add(new Benefit(Kind.DBT,"Trecho Viúva Graça","Pagamento eletrônico/AVI, 5% sobre tarifa integral",5,MINAS_CONTRACT,REVIEWED,true));
  list.add(new Benefit(Kind.NO_DUF,"Trecho Viúva Graça","Contrato esclarece que o DUF não se aplica ao trecho",null,MINAS_CONTRACT,REVIEWED,true));
  if(OfficialBlockingPlazas.blocking(t))
   list.add(new Benefit(Kind.EXEMPTION,"P05 Viúva Graça B","Seropédica ou Paracambi, vínculo por residência do proprietário ou emplacamento elegível. Cadastro e validação pela concessionária; EcoTaggy para P05. Consulte condições atuais.",
    100,MINAS_EXEMPT,REVIEWED,true));
  if(OfficialBlockingPlazas.blocking(t))
   list.add(new Benefit(Kind.EXEMPTION,"P05 Viúva Graça B",
    "Atualização de 07/12/2026 informa gratuidade aos elegíveis mediante identidade e comprovante de residência enquanto o cadastro é regularizado.",
    100,MINAS_UPDATE,REVIEWED,true));
  return List.copyOf(list);
 }
 /** Curated official entry points complement discovery for any concession. */
 static List<URI> seeds(NationalTollCatalog.Toll t){
  var urls=new LinkedHashSet<URI>();
  if(minas(t)){urls.add(MINAS_BENEFITS);urls.add(MINAS_EXEMPT);urls.add(MINAS_UPDATE);}
  for(String raw:t.sourceUrl().split("\\s+\\|\\s+"))try{
   URI u=URI.create(raw.strip());if(JurisdictionDiscovery.official(u))urls.add(u);
  }catch(RuntimeException ignored){}
  return List.copyOf(urls);
 }
 private static String plain(String body){
  return HtmlEntities.decode(body.replaceAll("(?is)<(script|style)\\b[^>]*>.*?</\\1>"," ")
   .replaceAll("(?i)</?(?:p|li|h[1-6]|br|tr|div)\\b[^>]*>","\n").replaceAll("(?s)<[^>]+>"," "));
 }
 private static final Pattern PERCENT=Pattern.compile("(?<![0-9])(\\d{1,2}|100)\\s*%");
 private static String plazaCode(NationalTollCatalog.Toll t){
  var m=Pattern.compile("(?i)\\bP0?(\\d{1,2})\\b").matcher(t.name());
  return m.find()?String.format(Locale.ROOT,"p%02d",Integer.parseInt(m.group(1))):"";
 }
 private static boolean codeMatches(String line,String code){
  if(code.isEmpty())return false;
  int n=Integer.parseInt(code.substring(1));
  return word(line,"p"+n)||word(line,code);
 }
 /** Parse only pages from a verified regulator or a verified operator origin. */
 static List<Benefit> inspect(NationalTollCatalog.Toll t,URI source,String body,LocalDate day,boolean trustedOperator){
  if(body==null||body.length()>2_000_000||!(JurisdictionDiscovery.official(source)||trustedOperator))return List.of();
  String text=plain(body);
  String[] lines=text.split("\\R");
  var out=new ArrayList<Benefit>();String code=plazaCode(t);
  boolean identity=trustedOperator||word(text,t.concession())||word(text,t.name());
  if(!identity)return List.of();
  boolean singlePlaza=!code.isEmpty()&&codeMatches(text,code)&&
   word(text,t.name().replaceFirst("(?i)^P0?[0-9]+\\s*","").replaceAll("[()]", ""));
  boolean concessionScope=trustedOperator&&
   (word(text,t.concession())||minas(t)&&word(text,"Ecovias Rio Minas")||minas(t)&&word(text,"EcoRioMinas"));
  for(int i=0;i<lines.length;i++){
   String line=lines[i].strip();if(line.length()>1200||line.isBlank())continue;
   String n=norm(line);
   boolean scoped=codeMatches(line,code)||word(line,t.name());
   boolean nearby=scoped;
   for(int j=Math.max(0,i-2);j<i;j++)if(codeMatches(lines[j],code)&&
     (word(lines[j],t.name())||word(lines[j],t.name().replaceFirst("(?i)^P0?[0-9]+\\s*","").replaceAll("[()]", ""))))nearby=true;
   if((scoped||concessionScope)&&n.contains("desconto")&&(word(n,"dbt")||n.contains("basico de tarifa"))){
    var p=PERCENT.matcher(line);
    if(p.find()){int percent=Integer.parseInt(p.group(1));if(percent>0&&percent<=100)
     out.add(new Benefit(Kind.DBT,scoped?t.name():t.concession(),"TAG/pista automática, conforme fonte",percent,source,day,false));}
   }
   if((scoped||nearby)&&word(n,"duf")&&
      (n.contains("nao se aplica")||n.contains("nao esta previsto")||n.contains("nao se aplica a")||n.contains("nao e aplicado")))
    out.add(new Benefit(Kind.NO_DUF,t.name(),"DUF não aplicável segundo a fonte",null,source,day,false));
   else if((scoped||concessionScope)&&word(n,"duf")&&n.contains("desconto")&&
       (n.contains("progressiv")||n.contains("mesma praca")||n.contains("frequente")))
    out.add(new Benefit(Kind.DUF,scoped?t.name():t.concession(),"Depende da frequência, sentido e regras da fonte. Confirmar tabela e exceções.",null,source,day,false));
   if((nearby||singlePlaza)&&(n.contains("isencao")||n.contains("gratuita")||n.contains("gratuidade"))&&
      !n.contains("nao ha isencao")&&!n.contains("nao se aplica")&&
      (n.contains("moradores")||n.contains("residentes"))){
    var m=Pattern.compile("(?iu)(?:moradores|residentes) (?:dos? )?munic[ií]pios de ([\\p{L} ,]+?)(?:[.\\n;]| que | mediante |$)").matcher(line);
    if(m.find())out.add(new Benefit(Kind.EXEMPTION,t.name(),"Moradores de "+m.group(1).strip()+". Verificar cadastro e condições na fonte.",null,source,day,false));
   }
  }
  return List.copyOf(out);
 }
 /** Search official documents, follow explicitly identified operator links, then inspect benefit pages. */
 public static Result discover(NationalTollCatalog.Toll t,LocalDate day,AdaptiveTollResearch.Search search,
   AdaptiveTollResearch.Read read){
  var found=new LinkedHashMap<String,Benefit>();var attempts=new ArrayList<String>();
  for(var b:reviewed(t))found.put(b.kind()+"|"+b.scope()+"|"+b.source(),b);
  var trusted=new HashSet<String>();
  if(minas(t))trusted.add("www.ecoviasriominas.com.br");
  var queue=new ArrayDeque<URI>(seeds(t));var seen=new HashSet<URI>();
  String scope=t.concession()+" "+t.road()+" "+t.name();
  if(search!=null)for(String q:List.of(scope+" isenção moradores pedágio",
    t.concession()+" benefícios tarifários DBT DUF exceções contrato")){
   try{for(var hit:search.search(q).stream().limit(8).toList())
    if(JurisdictionDiscovery.official(hit.url()))queue.addLast(hit.url());
   }catch(IOException|RuntimeException e){attempts.add("Busca indisponível");}
  }
  while(!queue.isEmpty()&&seen.size()<8){
   URI u=queue.removeFirst();if(!seen.add(u))continue;
   boolean official=JurisdictionDiscovery.official(u);
   boolean operator=JurisdictionDiscovery.publicHttps(u)&&trusted.contains(u.getHost().toLowerCase(Locale.ROOT));
   if(!official&&!operator)continue;
   try{
    String body=read.read(u);
    for(var b:inspect(t,u,body,day,operator)){
     // A concession-wide DUF cannot override a reviewed exclusion for this section.
     if(b.kind()==Kind.DUF&&reviewed(t).stream().anyMatch(x->x.kind()==Kind.NO_DUF))continue;
     if(reviewed(t).stream().noneMatch(x->x.kind()==b.kind()))
      found.putIfAbsent(b.kind()+"|"+b.scope()+"|"+b.source(),b);
    }
    if(official){
     String officialText=norm(plain(body));
     if(word(officialText,t.concession())&&word(officialText,t.road())&&word(officialText,t.uf()))
     for(URI link:AdaptiveTollResearch.operatorLinks(u,body,t.concession())){
      trusted.add(link.getHost().toLowerCase(Locale.ROOT));queue.addLast(link);
     }
    }else if(operator){
     // Follow only benefit/isenção links on this already verified operator host.
     var links=Pattern.compile("(?is)<a\\b[^>]*?href\\s*=\\s*[\\\"']([^\\\"']+)[\\\"'][^>]*>(.*?)</a>").matcher(body);
     while(links.find()){
      String label=norm(plain(links.group(2)));
      if(!(label.contains("beneficio")||label.contains("isencao")||label.contains("desconto")))continue;
      URI link=u.resolve(HtmlEntities.decode(links.group(1)));
      if(JurisdictionDiscovery.publicHttps(link)&&link.getHost().equalsIgnoreCase(u.getHost())&&!seen.contains(link))queue.addLast(link);
     }
    }
    attempts.add("Consultado · "+u);
   }catch(IOException|RuntimeException e){attempts.add("Indisponível · "+u);}
  }
  return new Result(new ArrayList<>(found.values()),attempts);
 }
 /** Include access cabins excluded from the subtotal so their own rules remain visible. */
 public static List<NationalTollCatalog.Toll> targets(TollRouteSimulator.Simulation sim,NationalTollCatalog.Catalog catalog){
  var out=new LinkedHashMap<String,NationalTollCatalog.Toll>();
  for(var p:sim.physical())out.putIfAbsent(p.toll().id(),p.toll());
  for(var p:sim.freeFlow())out.putIfAbsent(p.toll().id(),p.toll());
  var ids=new HashSet<String>(sim.blockingReview().excluded());ids.addAll(sim.blockingReview().pending());
  for(var t:catalog.tolls())if(ids.contains(t.id()))out.putIfAbsent(t.id(),t);
  return List.copyOf(out.values());
 }
 /** The default simulation uses the full official fare. Benefits are informational. */
 public static String reviewedForRoute(TollRouteSimulator.Simulation sim,NationalTollCatalog.Catalog catalog){
  var out=new StringBuilder();
  for(var t:targets(sim,catalog)){
   var benefits=reviewed(t);if(benefits.isEmpty())continue;
   out.append("\nBenefícios · ").append(t.name()).append("\n");
   for(var b:benefits)out.append(describe(b)).append("\n");
  }
  if(out.length()>0)out.append("Tarifa integral no total. Isenções pessoais exigem validação da concessionária.\n");
  return out.toString();
 }
 public static String describe(Benefit b){
  String label=switch(b.kind()){case DBT->"DBT";case DUF->"DUF";case NO_DUF->"Sem DUF";case EXEMPTION->"Isenção";};
  return label+" · "+b.scope()+(b.percent()==null?"":" · "+b.percent()+"%")+" · "+b.conditions()+
   "\n  Fonte: "+b.source()+" · consultada "+b.observed()+(b.reviewed()?" (referência revisada)":" (candidata)");
 }
}
