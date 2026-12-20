package br.com.pontopedagio.app;

import android.content.Context;
import br.com.pontopedagio.core.JurisdictionDiscovery;
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader;
import com.tom_roush.pdfbox.pdmodel.PDDocument;
import com.tom_roush.pdfbox.text.PDFTextStripper;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Optional online discovery. Only public road, UF, km and date are sent to the configured search. */
final class JurisdictionResearch {
 private static final String PREF="jurisdiction-research";
 static String endpoint(Context c){return c.getSharedPreferences(PREF,Context.MODE_PRIVATE).getString("endpoint","");}
 static void configure(Context c,String raw){
  String value=raw.strip();
  if(!value.isEmpty())new JurisdictionDiscovery.Searx(URI.create(value));
  c.getSharedPreferences(PREF,Context.MODE_PRIVATE).edit().putString("endpoint",value).apply();
 }
 static JurisdictionDiscovery.Result run(Context c,JurisdictionDiscovery.Segment segment,int queries,int pages){
  String base=endpoint(c);
  if(base.isBlank())return new JurisdictionDiscovery.Result(JurisdictionDiscovery.Status.UNRESOLVED,List.of(),List.of(),List.of(),
    List.of("Pesquisa de jurisdição não configurada."));
  PDFBoxResourceLoader.init(c.getApplicationContext());
  return JurisdictionDiscovery.discover(segment,new JurisdictionDiscovery.Searx(URI.create(base)),
    JurisdictionResearch::read,queries,pages);
 }
 static String read(URI original)throws IOException{
  URI u=original;
  boolean government=JurisdictionDiscovery.official(original);
  for(int redirects=0;redirects<=4;redirects++){
   if(government?!JurisdictionDiscovery.official(u):
      !JurisdictionDiscovery.publicHttps(u)||!original.getHost().equalsIgnoreCase(u.getHost()))
    throw new IOException("Redirecionamento fora da origem autorizada");
   if(!government)for(InetAddress address:InetAddress.getAllByName(u.getHost())){
    byte[] a=address.getAddress();int first=a[0]&255,second=a[1]&255;
    if(address.isAnyLocalAddress()||address.isLoopbackAddress()||address.isSiteLocalAddress()||
       address.isLinkLocalAddress()||address.isMulticastAddress()||
       (a.length==16&&(first&0xfe)==0xfc)||
       (a.length==4&&(first==0||first==127||first>=224||(first==100&&second>=64&&second<=127))))
     throw new IOException("Endereço de rede não público");
   }
   HttpURLConnection c=(HttpURLConnection)u.toURL().openConnection();
   c.setInstanceFollowRedirects(false);c.setConnectTimeout(8000);c.setReadTimeout(12000);
   c.setRequestProperty("User-Agent","PontoRota-PublicResearch/1.0");
   try{
    int status=c.getResponseCode();
    if(status>=300&&status<400){
     String location=c.getHeaderField("Location");
     if(location==null)throw new IOException("Redirecionamento inválido");
     u=u.resolve(location);continue;
    }
    if(status!=200)throw new IOException("HTTP "+status);
    byte[] bytes;
    try(var in=c.getInputStream();var out=new ByteArrayOutputStream()){
     byte[] buf=new byte[8192];int n;long start=System.nanoTime();
     while((n=in.read(buf))!=-1){
      if(out.size()+n>4_000_000||System.nanoTime()-start>20_000_000_000L)throw new IOException("Documento extenso");
      out.write(buf,0,n);
     }
     bytes=out.toByteArray();
    }
    if(bytes.length>=5&&new String(bytes,0,5,StandardCharsets.US_ASCII).equals("%PDF-")){
     try(var doc=PDDocument.load(bytes)){
      if(doc.getNumberOfPages()>50)throw new IOException("PDF extenso");
      var stripper=new PDFTextStripper();stripper.setSortByPosition(true);
      return stripper.getText(doc);
     }
    }
    return new String(bytes,StandardCharsets.UTF_8);
   }finally{c.disconnect();}
  }
  throw new IOException("Limite de redirecionamentos");
 }
 record Outcome(String detail,br.com.pontopedagio.core.NationalTollCatalog.Catalog outbound,
                br.com.pontopedagio.core.NationalTollCatalog.Catalog inbound,int applied){}
 /** Research and validate each leg independently. No unverified result changes a total. */
 static Outcome tariffs(Context c,br.com.pontopedagio.core.OpenRouting.Geometry ida,
                        br.com.pontopedagio.core.OpenRouting.Geometry volta,
                        br.com.pontopedagio.core.NationalTollCatalog.Catalog catalog,java.time.LocalDate day,
                        br.com.pontopedagio.core.FlowRouteOptions outbound,
                        br.com.pontopedagio.core.FlowRouteOptions inbound,
                        java.util.function.BooleanSupplier active){
  PDFBoxResourceLoader.init(c.getApplicationContext());
  String base=endpoint(c);
  var search=base.isBlank()?null:new JurisdictionDiscovery.Searx(URI.create(base));
  var cache=new HashMap<URI,String>();var failed=new HashSet<URI>();
  br.com.pontopedagio.core.AdaptiveTollResearch.Read reader=u->{
   if(!active.getAsBoolean()||failed.contains(u))throw new IOException("Fonte indisponível");
   if(cache.containsKey(u))return cache.get(u);
   try{String body=read(u);if(cache.size()<40)cache.put(u,body);return body;}
   catch(IOException e){failed.add(u);throw e;}
  };
  var geometries=List.of(ida,volta);
  var dates=List.of(outbound.departure()==null?day:outbound.departure().toLocalDate(),
                    inbound.departure()==null?day:inbound.departure().toLocalDate());
  var results=new HashMap<String,br.com.pontopedagio.core.AdaptiveTollResearch.Result>();
  var catalogs=new ArrayList<br.com.pontopedagio.core.NationalTollCatalog.Catalog>();
  var out=new StringBuilder("\n\nPesquisa de tarifas por trecho\n");
  if(search==null)out.append("Busca aberta sem servidor configurado. Conferência limitada às fontes já cadastradas.\n");
  int applied=0;
  for(int i=0;i<geometries.size();i++){
   var geometry=geometries.get(i);var legDay=dates.get(i);
   var leg=br.com.pontopedagio.core.RouteTariffConference.inspect(geometry,null,catalog,legDay).legs().get(0);
   var targets=new LinkedHashMap<String,br.com.pontopedagio.core.NationalTollCatalog.Toll>();
   var passage=new HashSet<String>();
   for(var row:leg.rows()){
    if(row.status()==br.com.pontopedagio.core.RouteTariffConference.Status.EXEMPT)continue;
    targets.putIfAbsent(row.toll().id(),row.toll());
    if(row.status()==br.com.pontopedagio.core.RouteTariffConference.Status.PENDING_PASSAGE)passage.add(row.toll().id());
   }
   for(var t:br.com.pontopedagio.core.TollRouteSimulator.unlocatedOnRoads(geometry,catalog)){
    if(!targets.containsKey(t.id())){targets.put(t.id(),t);passage.add(t.id());}
   }
   var legResults=new HashMap<String,br.com.pontopedagio.core.AdaptiveTollResearch.Result>();
   for(var t:targets.values()){
    if(!active.getAsBoolean())return null;
    String key=t.id()+"|"+legDay;
    var result=results.get(key);
    if(result==null){
     var seeds=new ArrayList<URI>();
     for(String raw:t.sourceUrl().split("\\s+\\|\\s+"))try{
      URI u=URI.create(raw.strip());if(JurisdictionDiscovery.official(u))seeds.add(u);
     }catch(RuntimeException ignored){}
     result=br.com.pontopedagio.core.AdaptiveTollResearch.investigate(t,legDay,
       q->search==null?List.of():search.search(q),reader,3,6,seeds);
     results.put(key,result);
    }
    legResults.put(t.id(),result);
   }
   var integrated=br.com.pontopedagio.core.ResearchTariffIntegration.apply(geometry,catalog,legDay,legResults);
   catalogs.add(integrated.catalog());applied+=integrated.applied().size();
   out.append("\n").append(i==0?"Ida":"Volta").append(" · ").append(legDay).append("\n");
   for(var t:targets.values()){
    var result=legResults.get(t.id());
    out.append(t.name()).append(" · ").append(t.road()).append("/").append(t.uf())
      .append(" km ").append(t.kmMeters()/1000.0).append(" · ")
      .append(integrated.applied().contains(t.id())?"tarifa aplicada ao motor":switch(result.status()){
       case CORROBORATED -> "valor coincidente, aplicação pendente";
       case CONFLICT -> "fontes divergentes";
       case CANDIDATES -> "tarifa candidata";
       case UNRESOLVED -> "sem comprovação";
      });
    if(passage.contains(t.id()))out.append(" · passagem a confirmar");
    out.append("\n");
    for(var f:result.findings())out.append("R$ ").append(f.price().toPlainString())
      .append(" · desde ").append(f.from()).append(" · ").append(f.source()).append("\n");
   }
  }
  if(search!=null&&active.getAsBoolean()){
   var roads=new LinkedHashSet<String>(ida.roads());roads.addAll(volta.roads());
   var discovered=br.com.pontopedagio.core.AdaptiveTollResearch.discoverLocations(roads,day,
    q->{if(!active.getAsBoolean())return List.of();return search.search(q);},reader);
   var known=new HashSet<String>();
   for(var t:catalog.tolls())known.add(t.road()+"|"+t.uf()+"|"+t.kmMeters());
   var missing=discovered.stream().filter(p->!known.contains(p.road()+"|"+p.uf()+"|"+p.kmMeters())).toList();
   if(!missing.isEmpty()){
    out.append("\nNovos pontos encontrados nas rodovias consultadas\n");
    for(var p:missing)out.append(p.name()).append(" · ").append(p.road()).append("/")
      .append(p.uf()).append(" km ").append(p.kmMeters()/1000.0)
      .append(" · passagem a confirmar\n").append(p.source()).append("\n");
   }
  }
  out.append("\nTarifas físicas aplicadas por sentido e data. Free Flow continua sujeito às regras de trecho do motor.");
  return new Outcome(out.toString(),catalogs.get(0),catalogs.get(1),applied);
 }
 private static String benefitKey(String id){
  return br.com.pontopedagio.core.TariffSourceMonitor.digest(id.getBytes(StandardCharsets.UTF_8));
 }
 private static List<br.com.pontopedagio.core.TollBenefitResearch.Benefit> cachedBenefits(Context c,String id){
  var out=new ArrayList<br.com.pontopedagio.core.TollBenefitResearch.Benefit>();
  try{
   var raw=new org.json.JSONArray(c.getSharedPreferences("public-toll-benefits-v1",Context.MODE_PRIVATE)
    .getString(benefitKey(id),"[]"));
   for(int i=0;i<Math.min(raw.length(),20);i++)try{
    var j=raw.getJSONObject(i);var u=URI.create(j.getString("source"));
    if(!JurisdictionDiscovery.publicHttps(u))continue;
    out.add(new br.com.pontopedagio.core.TollBenefitResearch.Benefit(
     br.com.pontopedagio.core.TollBenefitResearch.Kind.valueOf(j.getString("kind")),
     j.getString("scope"),j.getString("conditions"),j.isNull("percent")?null:j.getInt("percent"),u,
     java.time.LocalDate.parse(j.getString("observed")),false));
   }catch(Exception ignored){}
  }catch(Exception ignored){}
  return List.copyOf(out);
 }
 private static void cacheBenefits(Context c,String id,List<br.com.pontopedagio.core.TollBenefitResearch.Benefit> benefits){
  var raw=new org.json.JSONArray();
  for(var b:benefits)if(!b.reviewed()&&raw.length()<20)try{
   var j=new org.json.JSONObject();j.put("kind",b.kind().name());j.put("scope",b.scope());
   j.put("conditions",b.conditions());j.put("percent",b.percent());j.put("source",b.source().toString());
   j.put("observed",b.observed().toString());raw.put(j);
  }catch(org.json.JSONException ignored){}
  if(raw.length()>0)c.getSharedPreferences("public-toll-benefits-v1",Context.MODE_PRIVATE)
   .edit().putString(benefitKey(id),raw.toString()).apply();
 }
 /** Discover benefits for the actual passages, including separately identified access cabins.
  * Only public road and plaza names are sent to a configured search service.
  */
 static String benefits(Context c,br.com.pontopedagio.core.OpenRouting.Geometry ida,
                        br.com.pontopedagio.core.OpenRouting.Geometry volta,
                        br.com.pontopedagio.core.NationalTollCatalog.Catalog outbound,
                        br.com.pontopedagio.core.NationalTollCatalog.Catalog inbound,
                        java.time.LocalDate day,java.util.function.BooleanSupplier active){
  PDFBoxResourceLoader.init(c.getApplicationContext());
  String base=endpoint(c);
  var search=base.isBlank()?null:new JurisdictionDiscovery.Searx(URI.create(base));
  var pages=new HashMap<URI,String>();
  var queries=new HashMap<String,List<JurisdictionDiscovery.Hit>>();
  br.com.pontopedagio.core.AdaptiveTollResearch.Read reader=u->{
   if(!active.getAsBoolean())throw new IOException("Consulta encerrada");
   if(pages.containsKey(u))return pages.get(u);
   String body=read(u);if(pages.size()<160)pages.put(u,body);return body;
  };
  br.com.pontopedagio.core.AdaptiveTollResearch.Search finder=search==null?null:q->{
   if(!active.getAsBoolean())return List.of();
   if(queries.containsKey(q))return queries.get(q);
   var hits=search.search(q);queries.put(q,hits);return hits;
  };
  var targets=new LinkedHashMap<String,br.com.pontopedagio.core.NationalTollCatalog.Toll>();
  var gs=List.of(ida,volta);var catalogs=List.of(outbound,inbound);
  for(int i=0;i<gs.size();i++){
   var catalog=catalogs.get(i);
   var sim=br.com.pontopedagio.core.TollRouteSimulator.simulate(gs.get(i),catalog,day);
   for(var t:br.com.pontopedagio.core.TollBenefitResearch.targets(sim,catalog))targets.putIfAbsent(t.id(),t);
  }
  var out=new StringBuilder("\n\nPesquisa de benefícios tarifários\n");
  if(search==null)out.append("Busca aberta sem servidor configurado. Consultadas referências disponíveis.\n");
  int count=0;
  for(var t:targets.values()){
   if(!active.getAsBoolean())return "";
   var result=br.com.pontopedagio.core.TollBenefitResearch.discover(t,day,finder,reader);
   cacheBenefits(c,t.id(),result.benefits());
   var shown=new ArrayList<>(result.benefits());
   if(shown.stream().noneMatch(b->!b.reviewed())){
    var previous=cachedBenefits(c,t.id());
    if(!previous.isEmpty())shown.addAll(previous);
   }
   out.append("\n").append(t.name()).append(" · ").append(t.road()).append("/").append(t.uf()).append("\n");
   if(shown.isEmpty())out.append("Benefícios sem comprovação nesta pesquisa.\n");
   for(var b:shown)out.append(br.com.pontopedagio.core.TollBenefitResearch.describe(b)).append("\n");
   count++;
  }
  if(count==0)out.append("Nenhuma passagem identificada para pesquisar.\n");
  return out.append("O total usa a tarifa integral. Benefícios pessoais dependem de aprovação da concessionária.\n").toString();
 }
 /** Check a bounded set of nearby catalog candidates in both directions. */
 static String route(Context c,br.com.pontopedagio.core.OpenRouting.Geometry ida,
                     br.com.pontopedagio.core.OpenRouting.Geometry volta,
                     br.com.pontopedagio.core.NationalTollCatalog.Catalog catalog,java.time.LocalDate day){
  if(endpoint(c).isBlank())return "";
  var plazas=br.com.pontopedagio.core.NationalTollCatalog.toPlazaCatalog(catalog);
  var segments=new LinkedHashSet<JurisdictionDiscovery.Segment>();
  for(var geometry:List.of(ida,volta)){
   for(var candidate:br.com.pontopedagio.core.RouteCorridor.discover(geometry,plazas,day,80)){
    var p=candidate.plaza();
    try{segments.add(new JurisdictionDiscovery.Segment(p.road(),p.uf(),p.kmMeters(),day));}
    catch(IllegalArgumentException ignored){}
   }
  }
  var out=new StringBuilder("\n\nPesquisa online de jurisdição · candidatos próximos da rota\n");
  if(segments.isEmpty())return out.append("Nenhum km candidato no catálogo local. Use a pesquisa manual para um trecho conhecido.").toString();
  int count=0;
  for(var segment:segments){
   if(count++>=3)break;
   out.append("\n").append(segment.road()).append("/").append(segment.uf()).append(" km ").append(segment.km()).append("\n");
   out.append(describe(run(c,segment,3,4))).append("\n");
  }
  if(segments.size()>3){
   out.append("\nTrechos pendentes para pesquisa manual\n");int i=0;
   for(var segment:segments)if(i++>=3&&i<=23)
    out.append(segment.road()).append("/").append(segment.uf()).append(" km ").append(segment.km()).append("\n");
   if(segments.size()>23)out.append("Outros trechos pendentes · ").append(segments.size()-23).append("\n");
  }
  return out.toString();
 }
 static String describe(JurisdictionDiscovery.Result result){
  String status=switch(result.status()){
   case CANDIDATES -> "Indícios encontrados";
   case CONFLICT -> "Fontes conflitantes";
   case UNRESOLVED -> "Sem confirmação";
  };
  var out=new StringBuilder("Pesquisa de jurisdição · ").append(status).append("\n");
  for(var e:result.evidence()){
   out.append("\nFiscalização sugerida · ").append(e.regulator().isEmpty()?"A confirmar":e.regulator())
    .append("\nOperadora sugerida · ").append(e.operator().isEmpty()?"A confirmar":e.operator())
    .append("\nPeríodo · ").append(switch(e.period()){
     case WITHIN_EXPLICIT_RANGE -> "Dentro da faixa informada";
     case OUTSIDE_EXPLICIT_RANGE -> "Fora da faixa informada";
     case UNKNOWN -> "A confirmar";
    }).append("\n").append(e.source()).append("\n").append(e.excerpt()).append("\n");
  }
  for(var p:result.prices())out.append("\nTarifa integral candidata · R$ ").append(p.amount().toPlainString())
   .append("\n").append(p.source()).append("\n")
   .append(p.linkedFrom()==null?"":"Vinculado por "+p.linkedFrom()+"\n").append(p.excerpt()).append("\n");
  for(var d:result.documents())out.append("\nDocumento candidato · ").append(d.title()).append("\n").append(d.url()).append("\n");
  out.append("\nA vigência e o vínculo com o contrato exigem conferência. Nenhuma tarifa foi aprovada por esta pesquisa.");
  out.append("\nTentativas de pesquisa");
  for(String a:result.attempts())out.append("\n").append(a);
  return out.toString();
 }
}
