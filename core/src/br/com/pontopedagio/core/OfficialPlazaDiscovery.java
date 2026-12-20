package br.com.pontopedagio.core;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.time.*;
import java.util.*;
import java.util.regex.*;

/** Reconciles explicitly labelled official location and full-fare tables. Search hits alone never charge. */
public final class OfficialPlazaDiscovery {
 private OfficialPlazaDiscovery(){}
 public record Location(String name,String concession,String road,String uf,String city,int km,String lat,String lon,
                        String direction,String regulator,URI source) {}
 public record Fare(String name,String concession,String road,String uf,int km,BigDecimal price,
                    LocalDate from,LocalDate through,URI source,Instant observed) {}
 public record Proof(NationalTollCatalog.Toll toll,URI locationSource,URI fareSource) {}
 public record Result(NationalTollCatalog.Catalog catalog,List<Proof> proofs,List<String> pending,List<String> attempts){
  public Result{proofs=List.copyOf(proofs);pending=List.copyOf(pending);attempts=List.copyOf(attempts);}
 }
 private record TableRow(Map<String,String> cells) {
  String get(String... names){for(String n:names)if(cells.containsKey(n))return cells.get(n);return "";}
 }
 private static final Pattern TABLE=Pattern.compile("(?is)<table\\b[^>]*>(.*?)</table>");
 private static final Pattern ROW=Pattern.compile("(?is)<tr\\b[^>]*>(.*?)</tr>");
 private static final Pattern CELL=Pattern.compile("(?is)<(th|td)\\b[^>]*>(.*?)</(?:th|td)>");
 private static String plain(String s){
  return HtmlEntities.decode(s.replaceAll("(?is)<(script|style)\\b[^>]*>.*?</\\1>"," ")
   .replaceAll("(?i)</?(?:p|li|h[1-6]|br|div|tr)\\b[^>]*>","\n").replaceAll("(?s)<[^>]+>"," ")).strip();
 }
 private static String norm(String s){return NationalPlazaCatalog.norm(s==null?"":s).replace('_',' ');}
 private static List<TableRow> rows(String html){
  if(html==null||html.length()>2_000_000)return List.of();
  var out=new ArrayList<TableRow>();var tables=TABLE.matcher(html);
  while(tables.find()){
   var rows=ROW.matcher(tables.group(1));List<String> headers=List.of();
   while(rows.find()){
    var cells=CELL.matcher(rows.group(1));var values=new ArrayList<String>();boolean header=false;
    while(cells.find()){header|=cells.group(1).equalsIgnoreCase("th");values.add(plain(cells.group(2)).replaceAll("\\s+"," ").strip());}
    if(header){headers=values.stream().map(OfficialPlazaDiscovery::norm).toList();continue;}
    if(headers.isEmpty()||headers.size()!=values.size()||new HashSet<>(headers).size()!=headers.size())continue;
    var map=new HashMap<String,String>();for(int i=0;i<headers.size();i++)map.put(headers.get(i),values.get(i));
    out.add(new TableRow(map));if(out.size()>=5000)return List.copyOf(out);
   }
  }
  // PDF text and exported spreadsheets sometimes preserve explicit field labels or delimiters.
  if(!html.contains("<table")){
   var block=new HashMap<String,String>();
   for(String line:html.split("\n",-1)){
    var match=Pattern.compile("^\\s*([^:]{2,45})\\s*:\\s*(.{1,300})\\s*$").matcher(line);
    if(match.matches()){
     String k=norm(match.group(1));
     if(block.containsKey(k)){out.add(new TableRow(Map.copyOf(block)));block.clear();}
     block.put(k,match.group(2).strip());
    }else if(line.isBlank()&&!block.isEmpty()){out.add(new TableRow(Map.copyOf(block)));block.clear();}
    if(out.size()>=5000)break;
   }
   if(!block.isEmpty())out.add(new TableRow(Map.copyOf(block)));
  }
  return List.copyOf(out);
 }
 private static OptionalInt km(String s){
  try{
   String n=s.strip().replaceFirst("(?iu)^km\\s*","").strip();
   if(n.matches("\\d{1,4}\\+\\d{3}"))n=n.replace('+','.');
   if(!n.matches("\\d{1,4}(?:[.,]\\d{1,3})?"))return OptionalInt.empty();
   return OptionalInt.of(new BigDecimal(n.replace(',','.')).movePointRight(3).intValueExact());
  }catch(RuntimeException e){return OptionalInt.empty();}
 }
 private static Optional<String> coord(String s,boolean lat){
  try{
   String n=s.strip().replace(',','.');
   if(!n.matches("-?\\d{1,3}\\.\\d{4,10}"))return Optional.empty();
   double v=Double.parseDouble(n);
   if(lat?(v< -34||v>6):(v< -75||v> -32))return Optional.empty();
   return Optional.of(n);
  }catch(RuntimeException e){return Optional.empty();}
 }
 private static String direction(String s){
  String n=norm(s);
  if(Set.of("crescente e decrescente","crescente decrescente","decrescente e crescente",
    "ambos os sentidos","dois sentidos").contains(n))return "Crescente e Decrescente";
  if(n.equals("crescente"))return "Crescente";
  if(n.equals("decrescente"))return "Decrescente";
  return "";
 }
 private static String regulator(URI source,String explicit){
  String host=source.getHost().toLowerCase(Locale.ROOT),path=source.getPath().toLowerCase(Locale.ROOT);
  // A regulator named in a document does not establish the document's authority.

  if(host.endsWith("antt.gov.br")||host.equals("www.gov.br")&&path.startsWith("/antt/"))return "ANTT";
  if(host.endsWith("artesp.sp.gov.br"))return "ARTESP";
  if(host.endsWith("agetransp.rj.gov.br"))return "AGETRANSP";
  if(host.equals("artemig.mg.gov.br"))return "ARTEMIG";
  if(host.equals("agergs.rs.gov.br")||host.equals("www.agergs.rs.gov.br"))return "AGERGS";
  if(host.equals("agepar.pr.gov.br")||host.equals("www.agepar.pr.gov.br"))return "AGEPAR";
  if(host.equals("ager.mt.gov.br")||host.equals("www.ager.mt.gov.br"))return "AGER-MT";
  return "";
 }
 private static String road(String s){try{return NationalPlazaCatalog.normalizeRoad(s);}catch(RuntimeException e){return "";}}
 private static String key(String name,String concession,String road,String uf,int km){
  return norm(name)+"|"+norm(concession)+"|"+road+"|"+uf+"|"+km;
 }
 private static String key(Location l){return key(l.name(),l.concession(),l.road(),l.uf(),l.km());}
 private static String key(Fare f){return key(f.name(),f.concession(),f.road(),f.uf(),f.km());}
 private static String key(NationalTollCatalog.Toll t){return key(t.name(),t.concession(),t.road(),t.uf(),t.kmMeters());}
 private static String name(TableRow row){return row.get("praca","praca de pedagio","nome da praca","ponto de cobranca");}
 private static String concession(TableRow row){return row.get("concessionaria","concessao","operadora");}
 private static String uf(TableRow row){return row.get("uf","estado").toUpperCase(Locale.ROOT);}
 private static OptionalInt km(TableRow row){return km(row.get("km","quilometro","km de referencia","localizacao km"));}
 /** Only tables with explicit physical type, active status and charging direction qualify. */
 public static List<Location> locations(URI source,String html){
  if(!JurisdictionDiscovery.official(source))return List.of();
  var out=new ArrayList<Location>();
  for(var row:rows(html)){
   String name=name(row),con=concession(row),road=road(row.get("rodovia","via")),uf=uf(row),city=row.get("municipio","cidade");
   var km=km(row);var lat=coord(row.get("latitude","lat"),true);var lon=coord(row.get("longitude","long","lon"),false);
   String billing=row.get("sentido de cobranca");
   String dir=direction(billing.isBlank()?row.get("sentido"):billing);
   if(dir.isBlank()&&Set.of("bidirecional","bi direcional").contains(norm(billing)))dir="Crescente e Decrescente";
   String reg=regulator(source,row.get("reguladora","fiscalizadora","agencia reguladora"));
   String type=norm(row.get("tipo de cobranca","tipo de praca","tipo"));
   String status=norm(row.get("situacao","status","situacao operacional"));
   if(name.isBlank()||con.isBlank()||road.isBlank()||!NationalTollCatalog.ALL_UFS.contains(uf)||city.isBlank()||
      km.isEmpty()||lat.isEmpty()||lon.isEmpty()||dir.isBlank()||reg.isBlank()||
      !Set.of("praca fisica","fisica","cabine","praca de pedagio").contains(type)||
      !Set.of("ativa","ativo","em operacao","operacional").contains(status))continue;
   out.add(new Location(name,con,road,uf,city,km.getAsInt(),lat.get(),lon.get(),dir,reg,source));
  }
  return List.copyOf(out);
 }
 /** Full car fare requires an explicit dated act or a dated row. Discount columns never qualify. */
 public static List<Fare> fares(URI source,String html,LocalDate day,Instant observed){
  if(!JurisdictionDiscovery.official(source)||html==null||html.length()>2_000_000)return List.of();
  var pageDate=AdaptiveTollResearch.effective(plain(html));
  var out=new ArrayList<Fare>();
  for(var row:rows(html)){
   String name=name(row),con=concession(row),road=road(row.get("rodovia","via")),uf=uf(row);
   var km=km(row);String amount=row.get("tarifa integral automovel","tarifa integral categoria 1","tarifa automovel categoria 1");
   if(amount.isBlank())amount=row.get("tarifa integral de automovel");
   String start=row.get("vigencia inicial","inicio de vigencia","vigente desde");
   LocalDate from=pageDate.orElse(null),through=null;
   try{
    if(!start.isBlank())from=parseDate(start);
    String end=row.get("vigencia final","fim de vigencia","vigente ate");
    if(!end.isBlank())through=parseDate(end);
    // A page-wide end date without an unambiguous row must not be ignored.
    if(start.isBlank()&&Pattern.compile("(?iu)\\b(?:até|ate)\\s+\\d{2}/\\d{2}/\\d{4}").matcher(plain(html)).find())continue;
    if(from==null||day.isBefore(from)||through!=null&&day.isAfter(through)||!amount.matches("(?:R\\$\\s*)?\\d{1,4},\\d{2}"))continue;
    if(name.isBlank()||con.isBlank()||road.isBlank()||!NationalTollCatalog.ALL_UFS.contains(uf)||km.isEmpty())continue;
    var price=new BigDecimal(amount.replace("R$","").strip().replace(',','.'));
    out.add(new Fare(name,con,road,uf,km.getAsInt(),price,from,through,source,observed));
   }catch(RuntimeException ignored){}
  }
  return List.copyOf(out);
 }
 private static LocalDate parseDate(String s){
  String v=s.strip();return v.contains("/")?LocalDate.parse(v,java.time.format.DateTimeFormatter.ofPattern("dd/MM/uuuu")
   .withResolverStyle(java.time.format.ResolverStyle.STRICT)):LocalDate.parse(v);
 }
 private static boolean near(OpenRouting.Geometry g,Location l){
  return OfficialRioSpLocations.distanceToRoute(g,new GeoRouteMatcher.Coordinate(Double.parseDouble(l.lat()),Double.parseDouble(l.lon())))<=150;
 }
 /** Stage only route-relevant records. Conflicting official documents remain pending. */
 public static Result reconcile(OpenRouting.Geometry geometry,NationalTollCatalog.Catalog base,LocalDate day,
                                Instant observed,Collection<Location> locations,Collection<Fare> fares,List<String> attempts){
  var rows=new ArrayList<>(base.tolls());var proofs=new ArrayList<Proof>();var pending=new LinkedHashSet<String>();
  var grouped=new LinkedHashMap<String,List<Location>>();
  for(var l:locations)if(geometry.roads().contains(l.road()))grouped.computeIfAbsent(key(l),k->new ArrayList<>()).add(l);
  for(var entry:grouped.entrySet()){
   var ls=entry.getValue();if(ls.stream().noneMatch(x->near(geometry,x)))continue;
   var l=ls.get(0);
   if(ls.stream().anyMatch(x->!x.direction().equals(l.direction())||
      Math.hypot(GeoRouteMatcher.x(new GeoRouteMatcher.Coordinate(Double.parseDouble(l.lat()),Double.parseDouble(l.lon())),
       new GeoRouteMatcher.Coordinate(Double.parseDouble(x.lat()),Double.parseDouble(x.lon()))),
       GeoRouteMatcher.y(new GeoRouteMatcher.Coordinate(Double.parseDouble(l.lat()),Double.parseDouble(l.lon())),
       new GeoRouteMatcher.Coordinate(Double.parseDouble(x.lat()),Double.parseDouble(x.lon()))))>150)){
    pending.add(l.name()+" · localização ou sentido divergente");continue;
   }
   var existing=rows.stream().filter(t->t.road().equals(l.road())&&t.uf().equals(l.uf())&&t.kmMeters()==l.km()).toList();
   if(!existing.isEmpty()){
    if(existing.stream().noneMatch(t->key(t).equals(entry.getKey())))pending.add(l.name()+" · identidade diverge do catálogo");
    else for(var t:existing)if(key(t).equals(entry.getKey())){
     if(!t.direction().equalsIgnoreCase(l.direction())&&
       !(l.direction().equals("Crescente e Decrescente")&&Set.of("ambos","ambos os sentidos","bidirecional").contains(norm(t.direction()))))pending.add(l.name()+" · sentido diverge do catálogo");
     if(!t.latitude().isBlank()&&!t.longitude().isBlank())try{
      var a=new GeoRouteMatcher.Coordinate(Double.parseDouble(t.latitude().replace(',','.')),Double.parseDouble(t.longitude().replace(',','.')));
      var b=new GeoRouteMatcher.Coordinate(Double.parseDouble(l.lat()),Double.parseDouble(l.lon()));
      if(Math.hypot(GeoRouteMatcher.x(a,b),GeoRouteMatcher.y(a,b))>150)pending.add(l.name()+" · coordenadas divergem do catálogo");
     }catch(RuntimeException e){pending.add(l.name()+" · coordenadas do catálogo inválidas");}
     var prices=fares.stream().filter(f->key(f).equals(entry.getKey())&&
      l.regulator().equals(regulator(f.source(),""))&&!day.isBefore(f.from())&&(f.through()==null||!day.isAfter(f.through()))).toList();
     var current=t.verifiedTariff(1,day);
     if(current!=null&&prices.stream().anyMatch(f->current.compareTo(f.price())!=0))
      pending.add(l.name()+" · tarifa oficial diverge do catálogo");
    }
    continue;
   }
   var prices=fares.stream().filter(f->key(f).equals(entry.getKey())&&
      l.regulator().equals(regulator(f.source(),""))&&!day.isBefore(f.from())&&(f.through()==null||!day.isAfter(f.through()))).toList();
   if(prices.isEmpty()||prices.stream().map(f->f.price().stripTrailingZeros()).distinct().count()!=1){
    pending.add(l.name()+" · tarifa integral vigente ausente ou divergente");continue;
   }
   var f=prices.stream().max(Comparator.comparing(Fare::from)).orElseThrow();
   String id="official-discovery|"+entry.getKey();
   var t=new NationalTollCatalog.Toll(id,l.name(),l.concession(),l.road(),l.uf(),l.city(),l.km(),l.lat(),l.lon(),
    l.regulator(),l.direction(),"Praça física","Ativa",Map.of("categoria_1",f.price()),f.from(),f.through(),
    NationalTollCatalog.SourceKind.OFFICIAL_ANTT,f.source().toString(),observed);
   // State sources retain their actual authority classification.
   if(!l.regulator().equalsIgnoreCase("ANTT"))t=new NationalTollCatalog.Toll(t.id(),t.name(),t.concession(),t.road(),t.uf(),
    t.municipality(),t.kmMeters(),t.latitude(),t.longitude(),t.regulator(),t.direction(),t.type(),t.status(),t.tariffs(),
    t.validFrom(),t.validTo(),NationalTollCatalog.SourceKind.OFFICIAL_STATE,t.sourceUrl(),t.retrievedAt());
   rows.add(t);proofs.add(new Proof(t,l.source(),f.source()));
  }
  return new Result(new NationalTollCatalog.Catalog(rows,base.retrievedAt(),base.rejected(),base.coveredUfs()),proofs,
   new ArrayList<>(pending),attempts);
 }
 /** Search the public federal portal when no separate search service is configured. */
 public static List<JurisdictionDiscovery.Hit> governmentSearch(String query,AdaptiveTollResearch.Read read)throws IOException{
  if(query==null||query.isBlank()||query.length()>300)return List.of();
  URI root=URI.create("https://www.gov.br/pt-br/@@search?SearchableText="+
   java.net.URLEncoder.encode(query,"UTF-8"));
  String html=read.read(root);
  if(html==null||html.length()>4_000_000)return List.of();
  var links=Pattern.compile("(?is)<a\\b[^>]*?href\\s*=\\s*[\"']([^\"']+)[\"'][^>]*>(.*?)</a>").matcher(html);
  var hits=new LinkedHashMap<URI,JurisdictionDiscovery.Hit>();
  while(links.find())try{
   String label=plain(links.group(2)).replaceAll("\\s+"," ").strip();
   String n=norm(label);
   if(!n.matches(".*(?:pedagio|tarifa|rodovia|concessao|concessionaria|praca|resolucao|deliberacao).*"))continue;
   URI u=root.resolve(HtmlEntities.decode(links.group(1))).normalize();
   if(u.getFragment()!=null)u=URI.create(u.toString().split("#",2)[0]);
   if(JurisdictionDiscovery.official(u)&&!u.equals(root)&&!u.getPath().contains("@@search")&&
      !u.getPath().equals("/")&&u.getQuery()==null)
    hits.putIfAbsent(u,new JurisdictionDiscovery.Hit(u,label));
  }catch(RuntimeException ignored){}
  var tokens=Arrays.stream(norm(query).split(" ")).filter(x->x.length()>=4||x.matches("[0-9]{3}")).toList();
  return hits.values().stream().sorted(Comparator.comparingInt((JurisdictionDiscovery.Hit h)->{
   String text=norm(h.title()+" "+h.url().getPath());
   return (int)tokens.stream().filter(text::contains).count();
  }).reversed()).limit(8).toList();
 }
 /** Bounded search follows official hits and known official references only. */
 public static Result discover(OpenRouting.Geometry geometry,NationalTollCatalog.Catalog base,LocalDate day,Instant observed,
   AdaptiveTollResearch.Search search,AdaptiveTollResearch.Read read){
  var locations=new ArrayList<Location>();var fares=new ArrayList<Fare>();var attempts=new ArrayList<String>();
  var seen=new HashSet<URI>();var roads=geometry.roads().stream().filter(r->r.matches("(?i)[A-Z]{2}-[0-9]{2,3}")).distinct().limit(20).toList();
  if(search==null)attempts.add("Busca aberta indisponível");
  var sources=new LinkedHashSet<URI>();
  for(var t:base.tolls())if(roads.contains(t.road()))for(String raw:t.sourceUrl().split("\\s+\\|\\s+"))try{
   var u=URI.create(raw.strip());if(JurisdictionDiscovery.official(u)&&sources.size()<12)sources.add(u);
  }catch(RuntimeException ignored){}
  // Start with public regulatory directories even when no search endpoint is configured.
  var states=new LinkedHashSet<String>();
  for(var t:base.tolls())if(roads.contains(t.road()))states.add(t.uf());
  if(roads.stream().anyMatch(r->r.startsWith("BR-")))states.add("");
  for(String state:states)for(var lead:ResearchSources.leads(state))
   if(JurisdictionDiscovery.official(lead.url())&&sources.size()<18)sources.add(lead.url());
  if(search!=null)for(String road:roads){
   for(String query:List.of(road+" praças pedágio localização coordenadas concessionária sentido",
     road+" tarifa integral automóvel praça vigência resolução "+day.getYear())){
    try{for(var hit:search.search(query).stream().limit(5).toList()){
     URI u=hit.url();if(u.getFragment()!=null)try{u=URI.create(u.toString().split("#",2)[0]);}catch(RuntimeException e){continue;}
     if(JurisdictionDiscovery.official(u)&&sources.size()<32)sources.add(u);
    }}catch(IOException|RuntimeException e){attempts.add("Busca indisponível · "+road);}
   }
  }
  var queue=new ArrayDeque<URI>(sources);
  while(!queue.isEmpty()&&seen.size()<40){
   URI u=queue.removeFirst();if(!seen.add(u))continue;
   try{
    String body=read.read(u);locations.addAll(locations(u,body));fares.addAll(fares(u,body,day,observed));
    attempts.add("Consultado · "+u);
    var links=Pattern.compile("(?is)<a\\b[^>]*?href\\s*=\\s*[\"']([^\"']+)[\"'][^>]*>(.*?)</a>").matcher(body);
    while(queue.size()<40&&links.find()){
     String label=norm(plain(links.group(2)));
     if(!label.matches(".*(?:tarifa|pedagio|praca|concessao|resolucao|deliberacao).*"))continue;
     try{URI link=u.resolve(HtmlEntities.decode(links.group(1)));
      if(link.getFragment()!=null)link=URI.create(link.toString().split("#",2)[0]);
      if(JurisdictionDiscovery.official(link)&&!seen.contains(link))queue.addLast(link);
     }catch(RuntimeException ignored){}
    }
   }catch(IOException|RuntimeException e){attempts.add("Indisponível · "+u);}
  }
  return reconcile(geometry,base,day,observed,locations,fares,attempts);
 }
 /** Reuse previously validated discoveries. Old prices require a fresh check. */
 public static Result restore(OpenRouting.Geometry geometry,NationalTollCatalog.Catalog base,LocalDate day,
   Instant now,Collection<Proof> stored){
  var rows=new ArrayList<>(base.tolls());var pending=new LinkedHashSet<String>();
  for(var proof:stored)try{
   var t=proof.toll();
   if(!t.id().startsWith("official-discovery|")||!JurisdictionDiscovery.official(proof.locationSource())||
      !JurisdictionDiscovery.official(proof.fareSource())||!t.sourceUrl().equals(proof.fareSource().toString())||
      !geometry.roads().contains(t.road())||t.latitude().isBlank()||t.longitude().isBlank())continue;
   var l=new Location(t.name(),t.concession(),t.road(),t.uf(),t.municipality(),t.kmMeters(),t.latitude(),t.longitude(),t.direction(),t.regulator(),proof.locationSource());
   if(!near(geometry,l))continue;
   final var candidate=t;
   var existing=rows.stream().filter(x->x.road().equals(candidate.road())&&x.uf().equals(candidate.uf())&&x.kmMeters()==candidate.kmMeters()).toList();
   if(!existing.isEmpty()){
    if(existing.stream().noneMatch(x->key(x).equals(key(candidate))))pending.add(t.name()+" · cadastro armazenado diverge");
    continue;
   }
   if(t.retrievedAt().isAfter(now)||Duration.between(t.retrievedAt(),now).toDays()>30)
    t=new NationalTollCatalog.Toll(t.id(),t.name(),t.concession(),t.road(),t.uf(),t.municipality(),t.kmMeters(),
     t.latitude(),t.longitude(),t.regulator(),t.direction(),t.type(),t.status(),Map.of(),null,null,t.sourceKind(),t.sourceUrl(),t.retrievedAt());
   rows.add(t);
  }catch(RuntimeException ignored){}
  return new Result(new NationalTollCatalog.Catalog(rows,base.retrievedAt(),base.rejected(),base.coveredUfs()),List.of(),new ArrayList<>(pending),List.of());
 }
}
