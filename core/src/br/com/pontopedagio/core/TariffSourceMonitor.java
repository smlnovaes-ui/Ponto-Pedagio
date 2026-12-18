package br.com.pontopedagio.core;

import java.net.URI;
import java.security.MessageDigest;
import java.util.*;

/** Monitors registered official sources. A changed page is a lead, never a new tariff. */
public final class TariffSourceMonitor {
 private TariffSourceMonitor(){}
 private static final Set<String> OPERATORS=Set.of("www.rotadasbandeiras.com.br","eprsuldeminas.com.br",
  "nova381.com","www.ecoviaslestepaulista.com.br","rodovias.motiva.com.br","www.ecoviasriominas.com.br");
 public static boolean allowed(URI u){
  if(u==null||!"https".equalsIgnoreCase(u.getScheme())||u.getHost()==null||u.getUserInfo()!=null||
    u.getPort()!=-1||u.getFragment()!=null)return false;
  String host=u.getHost().toLowerCase(Locale.ROOT);
  return host.endsWith(".gov.br")||host.equals("gov.br")||OPERATORS.contains(host);
 }
 public static List<URI> sources(NationalTollCatalog.Catalog catalog){
  var urls=new TreeSet<String>();
  urls.add(OfficialDutraFreeFlow.SOURCE);
  for(var t:catalog.tolls()){
   if(!Set.of(NationalTollCatalog.SourceKind.OFFICIAL_ANTT,NationalTollCatalog.SourceKind.OFFICIAL_STATE,
     NationalTollCatalog.SourceKind.OFFICIAL_OPERATOR).contains(t.sourceKind()))continue;
   for(String raw:t.sourceUrl().split("\\s+\\|\\s+"))try{
    var u=URI.create(raw.strip());if(allowed(u))urls.add(u.toString());
   }catch(IllegalArgumentException ignored){}
  }
  return urls.stream().map(URI::create).toList();
 }
 public record Discovery(List<URI> roots,int unresolved){
  public Discovery{roots=List.copyOf(roots);}
 }
 public static List<URI> stateSeeds(NationalTollCatalog.Catalog catalog){
  var seeds=new TreeSet<String>();
  for(String uf:catalog.coveredUfs())for(var lead:ResearchSources.leads(uf)){
   URI u=lead.url();String host=u.getHost();
   if(host!=null&&!host.contains("antt")&&allowed(u))seeds.add(u.toString());
  }
  return seeds.stream().map(URI::create).toList();
 }
 private static double distanceFromLorena(NationalTollCatalog.Toll t){
  try{
   double lat=Double.parseDouble(t.latitude().replace(',','.')),lon=Double.parseDouble(t.longitude().replace(',','.'));
   if(!Double.isFinite(lat)||!Double.isFinite(lon)||Math.abs(lat)>90||Math.abs(lon)>180)return Double.POSITIVE_INFINITY;
   double a=Math.pow(Math.sin(Math.toRadians(lat+22.7368)/2),2)+Math.cos(Math.toRadians(lat))*
    Math.cos(Math.toRadians(-22.7368))*Math.pow(Math.sin(Math.toRadians(lon+45.1071)/2),2);
   return 12742*Math.asin(Math.sqrt(Math.min(1,a)));
  }catch(RuntimeException ex){return Double.POSITIVE_INFINITY;}
 }
 /** Federal discovery is a lead. Ambiguous names remain unresolved. */
 public static Discovery discoverRoots(SourceDiscovery.Page directory,NationalTollCatalog.Catalog catalog){
  var distances=new LinkedHashMap<String,Double>();
  for(var t:catalog.tolls())if(TollSemantics.active(t)&&!t.concession().isBlank()){
   String name=t.concession().strip();if(NationalPlazaCatalog.norm(name).equals("motiva_riosp"))name="RioSP";
   if(name.length()>=3)distances.merge(name,distanceFromLorena(t),Math::min);
  }
  var matches=SourceDiscovery.concessions(directory,distances.keySet());
  var roots=new HashMap<URI,Double>();int unresolved=0;
  for(var e:distances.entrySet()){
   var links=matches.get(e.getKey()).stream().filter(l->l.status()==SourceDiscovery.ContractStatus.UNCONFIRMED).toList();
   if(links.size()!=1){unresolved++;continue;}
   roots.merge(links.get(0).url(),e.getValue(),Math::min);
  }
  var ordered=new ArrayList<>(roots.keySet());
  ordered.sort(Comparator.<URI>comparingDouble(roots::get).thenComparing(URI::toString));
  return new Discovery(ordered,unresolved);
 }
 public static String digest(byte[] bytes){
  try{var out=new StringBuilder();for(byte b:MessageDigest.getInstance("SHA-256").digest(bytes))out.append(String.format(Locale.ROOT,"%02x",b&255));return out.toString();}
  catch(Exception e){throw new IllegalStateException(e);}
 }
 public enum Change { BASELINE, UNCHANGED, CHANGED }
 public static Change compare(String previous,String current){
  if(current==null||!current.matches("[0-9a-f]{64}"))throw new IllegalArgumentException("Hash inválido");
  if(previous==null||previous.isEmpty())return Change.BASELINE;
  return previous.equals(current)?Change.UNCHANGED:Change.CHANGED;
 }
}
