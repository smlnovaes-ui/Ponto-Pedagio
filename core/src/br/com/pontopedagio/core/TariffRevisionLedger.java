package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;

/** Dated, official revisions for explicitly mapped physical plazas. */
public final class TariffRevisionLedger {
 private TariffRevisionLedger(){}
 public record Identity(String id,String concession,String road,String uf,int km) {
  public Identity { if(List.of(id,concession,road,uf).stream().anyMatch(String::isBlank)||km<0)throw new IllegalArgumentException("Identidade incompleta"); }
  public static Identity of(NationalTollCatalog.Toll t){return new Identity(t.id(),t.concession(),t.road(),t.uf(),t.kmMeters());}
 }
 public record Revision(Identity identity,LocalDate from,LocalDate through,BigDecimal price,
                        URI source,String sha256,Instant observed,BigDecimal holidayPrice) {
  public Revision(Identity identity,LocalDate from,LocalDate through,BigDecimal price,URI source,String sha256,Instant observed){
   this(identity,from,through,price,source,sha256,observed,null);
  }
  public Revision {
   Objects.requireNonNull(identity);Objects.requireNonNull(from);Objects.requireNonNull(price);Objects.requireNonNull(source);Objects.requireNonNull(observed);
   if(holidayPrice!=null&&(holidayPrice.signum()<0||holidayPrice.scale()>2||
      !source.equals(URI.create("https://www.agetransp.rj.gov.br/operadoras/vialagos")))||
      price.signum()<0||price.scale()>2||through!=null&&through.isBefore(from)||!sha256.matches("[0-9a-f]{64}")||
     !(SourceDiscovery.allowed(source)||AnttLegislation.allowed(source)||ArtespPublicationReader.allowed(source)||StateTariffReader.allowed(source))||observed.equals(Instant.EPOCH))throw new IllegalArgumentException("Revisão inválida");
  }
 }
 public record Policy(URI concessionRoot,Map<Integer,List<Identity>> plazas) {
  public Policy {
   if(!SourceDiscovery.allowed(concessionRoot)||plazas.isEmpty())throw new IllegalArgumentException("Escopo inválido");
   var copy=new TreeMap<Integer,List<Identity>>();
   plazas.forEach((n,ids)->{if(n<=0||ids.isEmpty())throw new IllegalArgumentException("Praça inválida");copy.put(n,List.copyOf(ids));});
   plazas=Collections.unmodifiableMap(copy);
  }
 }
 /** Only a linked official decision with an explicit effective date and a complete, unambiguous category-one table can be applied. */
 public static List<Revision> fromAct(Policy policy,SourceDiscovery.HistoryLink document,RegulatoryActReader.Result act,
                                      NationalTollCatalog.Catalog catalog) {
  String label=NationalPlazaCatalog.norm(document.label());
  String root=policy.concessionRoot().getPath().replaceFirst("/$","")+"/revisoes-e-reajustes/";
  if(!SourceDiscovery.historyDocumentLink(document)||!act.source().equals(document.url())||
     !document.url().getPath().startsWith(root)||!(label.startsWith("decisao")||label.startsWith("deliberacao")||label.startsWith("resolucao"))||
     act.status()!=RegulatoryActReader.Status.CANDIDATE||act.effective()==null)return List.of();
  return mapped(policy,act.effective(),act.rows(),act.source(),act.hash(),act.fetchedAt(),catalog);
 }
 public static List<Revision> fromLegislation(Policy policy,SourceDiscovery.HistoryLink document,
     AnttLegislation.Result act,NationalTollCatalog.Catalog catalog){
  String root=policy.concessionRoot().getPath().replaceFirst("/$","")+"/revisoes-e-reajustes/";
  if(!SourceDiscovery.historyDocumentLink(document)||!document.url().getPath().startsWith(root)||
     !act.document().equals(document.url())||!AnttLegislation.allowed(act.source())||act.effective()==null)return List.of();
  return mapped(policy,act.effective(),act.rows(),act.source(),act.hash(),act.observed(),catalog);
 }
 private static List<Revision> mapped(Policy policy,LocalDate effective,List<RegulatoryActReader.Row> rows,
     URI source,String hash,Instant observed,NationalTollCatalog.Catalog catalog){
  var prices=new HashMap<Integer,Long>();
  for(var row:rows)if(prices.putIfAbsent(row.plazaNumber(),row.cents())!=null)return List.of();
  if(!prices.keySet().containsAll(policy.plazas().keySet()))return List.of();
  var byId=new HashMap<String,List<NationalTollCatalog.Toll>>();
  for(var t:catalog.tolls())byId.computeIfAbsent(t.id(),k->new ArrayList<>()).add(t);
  var out=new ArrayList<Revision>();var seen=new HashSet<String>();
  for(var entry:policy.plazas().entrySet())for(var identity:entry.getValue()){
   var matches=byId.getOrDefault(identity.id(),List.of());
   if(matches.size()!=1||!Identity.of(matches.get(0)).equals(identity)||!seen.add(identity.id()))return List.of();
   var t=matches.get(0);
   if(!TollSemantics.confirmedActive(t)||TollSemantics.kind(t)!=TollSemantics.Kind.PHYSICAL||
      t.validFrom()!=null&&effective.isBefore(t.validFrom()))return List.of();
   var price=BigDecimal.valueOf(prices.get(entry.getKey()),2);
   if(effective.equals(t.validFrom())&&t.carTariff()!=null&&price.compareTo(t.carTariff())!=0)return List.of();
   out.add(new Revision(identity,effective,null,price,source,hash,observed));
  }
  return List.copyOf(out);
 }
 /** Reject competing prices for the same plaza and start date. */
 public static List<Revision> merge(Collection<Revision> old,Collection<Revision> incoming) {
  var map=new LinkedHashMap<String,Revision>();
  for(var r:concat(old,incoming)){
   String key=r.identity().id()+"\u0000"+r.from();var previous=map.get(key);
   if(previous!=null&&(!previous.identity().equals(r.identity())||previous.price().compareTo(r.price())!=0||
       !Objects.equals(previous.through(),r.through())||!Objects.equals(previous.holidayPrice(),r.holidayPrice())))throw new IllegalArgumentException("Revisões conflitantes");
   if(previous==null||r.observed().isAfter(previous.observed()))map.put(key,r);
  }
  return List.copyOf(map.values());
 }
 private static List<Revision> concat(Collection<Revision> a,Collection<Revision> b){var all=new ArrayList<Revision>(a);all.addAll(b);return all;}
 public static NationalTollCatalog.Catalog attach(NationalTollCatalog.Catalog catalog,Collection<Revision> revisions) {
  var byId=new HashMap<String,List<Revision>>();
  for(var r:merge(List.of(),revisions))byId.computeIfAbsent(r.identity().id(),k->new ArrayList<>()).add(r);
  var rows=new ArrayList<NationalTollCatalog.Toll>();
  for(var t:catalog.tolls()){
   var matching=byId.getOrDefault(t.id(),List.of()).stream().filter(r->r.identity().equals(Identity.of(t))&&
    (t.validFrom()==null||!r.from().isBefore(t.validFrom()))).toList();
   rows.add(new NationalTollCatalog.Toll(t.id(),t.name(),t.concession(),t.road(),t.uf(),t.municipality(),t.kmMeters(),
    t.latitude(),t.longitude(),t.regulator(),t.direction(),t.type(),t.status(),t.tariffs(),t.validFrom(),t.validTo(),
    t.sourceKind(),t.sourceUrl(),t.retrievedAt(),matching));
  }
  return new NationalTollCatalog.Catalog(rows,catalog.retrievedAt(),catalog.rejected(),catalog.coveredUfs());
 }
 private static String b64(String s){return Base64.getEncoder().encodeToString(s.getBytes(StandardCharsets.UTF_8));}
 private static String unb64(String s){return new String(Base64.getDecoder().decode(s),StandardCharsets.UTF_8);}
 public static String encode(Collection<Revision> revisions){
  var out=new StringBuilder("PONTO_TARIFAS_V1\n");
  for(var r:merge(List.of(),revisions)){
   var i=r.identity();String[] fields={i.id(),i.concession(),i.road(),i.uf(),Integer.toString(i.km()),
    r.from().toString(),r.through()==null?"":r.through().toString(),r.price().toPlainString(),r.source().toString(),r.sha256(),r.observed().toString()};
   out.append(String.join("\t",Arrays.stream(fields).map(TariffRevisionLedger::b64).toList()));
   if(r.holidayPrice()!=null)out.append('\t').append(b64(r.holidayPrice().toPlainString()));
   out.append('\n');
  }
  return out.toString();
 }
 public static List<Revision> decode(String text){
  if(text.length()>2_000_000)throw new IllegalArgumentException("Registro extenso");
  String[] lines=text.split("\n");if(lines.length==0||!lines[0].equals("PONTO_TARIFAS_V1"))throw new IllegalArgumentException("Registro inválido");
  var out=new ArrayList<Revision>();
  for(int n=1;n<lines.length;n++)if(!lines[n].isBlank()){
   var f=Arrays.stream(lines[n].split("\t",-1)).map(TariffRevisionLedger::unb64).toArray(String[]::new);
   if(f.length!=11&&f.length!=12)throw new IllegalArgumentException("Linha inválida");
   out.add(new Revision(new Identity(f[0],f[1],f[2],f[3],Integer.parseInt(f[4])),LocalDate.parse(f[5]),
    f[6].isEmpty()?null:LocalDate.parse(f[6]),new BigDecimal(f[7]),URI.create(f[8]),f[9],Instant.parse(f[10]),f.length==12?new BigDecimal(f[11]):null));
  }
  return merge(List.of(),out);
 }
}
