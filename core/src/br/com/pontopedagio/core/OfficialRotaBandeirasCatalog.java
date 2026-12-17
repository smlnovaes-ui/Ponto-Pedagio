package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.regex.*;

/** Full, non-subscriber passenger-car prices. Ponto a Ponto discounts are a separate scheme. */
public final class OfficialRotaBandeirasCatalog {
 private OfficialRotaBandeirasCatalog(){}
 public static final String URL="https://www.rotadasbandeiras.com.br/show.aspx?idCanal=%2BuKQ0e5BDOr40d8cNsvSrA%3D%3D";
 public static final Instant OBSERVED=Instant.parse("2026-12-17T20:12:00Z");
 public static final String PAP_URL="https://www.rotadasbandeiras.com.br/show.aspx?idCanal=tAPHQTA2HDKNxUfAPCJRCw%3D%3D";
 private static final LocalDate START=LocalDate.of(2026,7,1);
 private record Site(String name,String road,int km,String price,String direction){}
 private static final List<Site> SITES=List.of(
  new Site("Igaratá","SP-065",26500,"14.00","Norte/Sul"),
  new Site("Atibaia","SP-065",79900,"11.10","Norte/Sul"),
  new Site("Itatiba","SP-065",110100,"16.10","Norte/Sul"),
  new Site("Paulínia A","SP-332",135500,"12.60","Norte/Sul"),
  new Site("Paulínia B","SP-332",132500,"17.50","Norte"),
  new Site("Engenheiro Coelho","SP-332",159700,"9.60","Norte/Sul"),
  new Site("Jundiaí","SP-360",77100,"6.40","Norte/Sul"),
  new Site("Louveira","SP-063",10370,"4.10","Leste/Oeste"));
 private record Pap(String name,String road,int km,String price){}
 private static final List<Pap> PAP=List.of(
  new Pap("Pórtico km 74 (PaP)","SP-360",74000,"4.00"),
  new Pap("Pórtico Jundiaí (PaP)","SP-360",77100,"2.40"),
  new Pap("Paulínia Jd. Betel (PaP)","SP-332",119100,"5.80"),
  new Pap("Pórtico Paulínia A (PaP)","SP-332",135500,"6.80"),
  new Pap("Pórtico Paulínia B (PaP)","SP-332",132550,"5.90"),
  new Pap("Pórtico Cosmópolis (PaP)","SP-332",146500,"1.40"),
  new Pap("Pórtico Engº Coelho (PaP)","SP-332",159700,"8.20"));
 private static Optional<Pap> pap(NationalTollCatalog.Toll t){
  if(!t.uf().equals("SP")||!NationalPlazaCatalog.norm(t.concession()).contains("rota_das_bandeiras"))return Optional.empty();
  String name=NationalPlazaCatalog.norm(t.name()).replace("eng_o_coelho","eng_coelho").replace("eng_coelho","engenheiro_coelho");
  return PAP.stream().filter(p->p.road().equals(t.road())&&p.km()==t.kmMeters()&&
   NationalPlazaCatalog.norm(p.name()).replace("eng_o_coelho","eng_coelho").replace("eng_coelho","engenheiro_coelho").equals(name)).findFirst();
 }
 private static Optional<Site> find(NationalTollCatalog.Toll t){
  if(!t.uf().equals("SP")||!NationalPlazaCatalog.norm(t.concession()).contains("rota_das_bandeiras")||
    TollSemantics.kind(t)!=TollSemantics.Kind.PHYSICAL||!TollSemantics.confirmedActive(t))return Optional.empty();
  return SITES.stream().filter(s->s.road().equals(t.road())&&Math.abs(s.km()-t.kmMeters())<=100&&
   NationalPlazaCatalog.norm(s.name()).equals(NationalPlazaCatalog.norm(t.name()))).findFirst();
 }
 public static boolean hasEvidence(NationalTollCatalog.Toll t){return t.sourceUrl().equals(URL)&&find(t).isPresent();}
 public static NationalTollCatalog.Catalog apply(NationalTollCatalog.Catalog catalog){return apply(catalog,OBSERVED,true,true);}
 private static NationalTollCatalog.Catalog apply(NationalTollCatalog.Catalog catalog,Instant observed,boolean physical,boolean optionalRates){
  var rows=new ArrayList<NationalTollCatalog.Toll>();var found=new HashSet<Site>();
  LocalDate day=observed.atZone(ZoneId.of("America/Sao_Paulo")).toLocalDate();
  for(var t:catalog.tolls()){
   var optional=pap(t);
   if(optional.isPresent()){
    if(optionalRates&&!t.retrievedAt().isAfter(observed)){
     var p=optional.get();
     t=new NationalTollCatalog.Toll(t.id(),t.name(),t.concession(),t.road(),t.uf(),t.municipality(),t.kmMeters(),
      t.latitude(),t.longitude(),t.regulator(),"", "Ponto a Ponto opcional — não cumulativo",t.status(),
      Map.of("pap_opcional",new BigDecimal(p.price())),START,null,NationalTollCatalog.SourceKind.OFFICIAL_OPERATOR,PAP_URL,observed);
    }
    rows.add(t);continue;
   }
   var match=find(t);
   if(match.isPresent()){
    Site s=match.get();found.add(s);
    if(!physical||t.retrievedAt().isAfter(observed)||(t.validFrom()!=null&&t.validFrom().isAfter(day))){rows.add(t);continue;}
    t=updated(t,s,observed);
   }
   rows.add(t);
  }
  // A published plaza without surveyed coordinates remains an unlocated lead.
  for(Site s:SITES)if(physical&&!found.contains(s)){
   String id="rota-bandeiras-"+s.road()+"-"+s.km();
   if(rows.stream().anyMatch(t->t.id().equals(id)))continue;
   var t=new NationalTollCatalog.Toll(id,s.name(),"Concessionária Rota das Bandeiras S.A.",s.road(),"SP",
    s.name().replace(" A","").replace(" B",""),s.km(),"","","ARTESP","","Praça física","Ativa",
    Map.of(),null,null,NationalTollCatalog.SourceKind.OFFICIAL_OPERATOR,URL,observed);
   rows.add(updated(t,s,observed));
  }
  return new NationalTollCatalog.Catalog(rows,catalog.retrievedAt(),catalog.rejected(),catalog.coveredUfs());
 }
 private static NationalTollCatalog.Toll updated(NationalTollCatalog.Toll t,Site s,Instant observed){
  return new NationalTollCatalog.Toll(t.id(),t.name(),t.concession(),t.road(),t.uf(),t.municipality(),t.kmMeters(),
   t.latitude(),t.longitude(),t.regulator(),s.direction().equals("Norte")?"Norte":"Crescente e Decrescente",
   t.type(),t.status(),Map.of("categoria_1",new BigDecimal(s.price())),START,null,
   NationalTollCatalog.SourceKind.OFFICIAL_OPERATOR,URL,observed);
 }
 /** Reobserve only if every reviewed row and its direction still agrees. */
 public static NationalTollCatalog.Catalog reobservePap(NationalTollCatalog.Catalog catalog,String html,Instant observed){
  if(html==null||html.length()>2_000_000)throw new IllegalArgumentException("Tabela PaP inválida");
  String text=java.text.Normalizer.normalize(HtmlEntities.decode(html.replaceAll("(?s)<[^>]+>"," ")),java.text.Normalizer.Form.NFD)
   .replaceAll("\\p{M}","").toLowerCase(Locale.ROOT).replaceAll("\\s+"," ");
  int heading=text.indexOf("os valores praticados no sistema ponto a ponto");
  int from=text.indexOf("a partir de 01 de julho de 2026");
  if(heading<0||from<0||from>heading||heading-from>80||!text.contains("adesao ao sistema ponto a ponto"))
   throw new IllegalArgumentException("Adesão PaP não confirmada");
  for(String row:List.of("portico 74+000 r$ 4,00","praca de jundiai 77+100 r$ 2,40",
    "portico betel 119+100 r$ 5,80","praca de paulinia a 135+500 r$ 6,80","praca de paulinia b 132+550 r$ 5,90",
    "portico cosmopolis 146+500 r$ 1,40","praca de eng. coelho 159+700 r$ 8,20"))
   if(!text.contains(row))throw new IllegalArgumentException("Tabela PaP alterada");
  return apply(catalog,observed,false,true);
 }
 public static NationalTollCatalog.Catalog reobserve(NationalTollCatalog.Catalog catalog,String html,Instant observed){
  if(html==null||html.length()>2_000_000||!html.contains("01/07/2026")&&!html.contains("01/07/2027"))
   throw new IllegalArgumentException("Tabela Rota das Bandeiras inválida");
  int date=html.indexOf("01/07/2026");
  int start=html.indexOf("<table",date),end=html.indexOf("</table>",start);
  if(date<0||start<0||start-date>1000||end<0)throw new IllegalArgumentException("Tabela atual não localizada");
  if(html.indexOf("<table")!=start)throw new IllegalArgumentException("Há tabela anterior à versão revisada");
  html=html.substring(start,end+8);
  var rows=Pattern.compile("(?is)<tr\\b[^>]*>(.*?)</tr>").matcher(html);
  var cell=Pattern.compile("(?is)<td\\b[^>]*>(.*?)</td>");
  var verified=new HashSet<Site>();
  while(rows.find()){
   var cells=cell.matcher(rows.group(1));var values=new ArrayList<String>();
   while(cells.find())values.add(HtmlEntities.decode(cells.group(1).replaceAll("<[^>]+>"," ")).strip());
   if(values.size()!=7)continue;
   String name=NationalPlazaCatalog.norm(values.get(0));
   if(name.startsWith("eng_")||name.startsWith("engº"))name="engenheiro_coelho";
   for(Site s:SITES)if(NationalPlazaCatalog.norm(s.name()).equals(name)&&s.road().equals(values.get(1))){
    try{
     int km=new BigDecimal(values.get(2).replace(',','.')).movePointRight(3).intValueExact();
     BigDecimal price=new BigDecimal(values.get(3).replace("R$","").strip().replace(',','.'));
     if(Math.abs(km-s.km())>100||price.compareTo(new BigDecimal(s.price()))!=0||!values.get(6).equals(s.direction()))
      throw new IllegalArgumentException("Tabela Rota das Bandeiras alterada");
     verified.add(s);
    }catch(ArithmeticException|NumberFormatException ex){throw new IllegalArgumentException("Linha tarifária inválida",ex);}
   }
  }
  if(verified.size()!=SITES.size())throw new IllegalArgumentException("Tabela Rota das Bandeiras incompleta");
  return apply(catalog,observed,true,false);
 }
}
