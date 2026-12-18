package br.com.pontopedagio.core;

import java.net.URI;
import java.security.MessageDigest;
import java.util.*;

/** Monitors registered official sources. A changed page is a lead, never a new tariff. */
public final class TariffSourceMonitor {
 private TariffSourceMonitor(){}
 private static final Set<String> OPERATORS=Set.of("novolitoral.com.br","www.novolitoral.com.br","www.rotadasbandeiras.com.br","eprsuldeminas.com.br",
  "nova381.com","www.ecoviaslestepaulista.com.br","rodovias.motiva.com.br","www.ecoviasriominas.com.br");
 public static boolean allowed(URI u){
  if(u==null||!"https".equalsIgnoreCase(u.getScheme())||u.getHost()==null||u.getUserInfo()!=null||
    u.getPort()!=-1||u.getFragment()!=null)return false;
  String host=u.getHost().toLowerCase(Locale.ROOT);
  return host.endsWith(".gov.br")||host.equals("gov.br")||OPERATORS.contains(host);
 }
 public static List<URI> sources(NationalTollCatalog.Catalog catalog){
  var ranks=new HashMap<String,CoveragePriority.Rank>();
  for(var t:catalog.tolls()){
   if(!Set.of(NationalTollCatalog.SourceKind.OFFICIAL_ANTT,NationalTollCatalog.SourceKind.OFFICIAL_STATE,
     NationalTollCatalog.SourceKind.OFFICIAL_OPERATOR).contains(t.sourceKind()))continue;
   for(String raw:t.sourceUrl().split("\\s+\\|\\s+"))try{
    var u=URI.create(raw.strip());if(allowed(u))ranks.merge(u.toString(),CoveragePriority.rank(t),
      (a,b)->a.compareTo(b)<=0?a:b);
   }catch(IllegalArgumentException ignored){}
  }
  var urls=new ArrayList<>(ranks.keySet());
  urls.sort(Comparator.<String,CoveragePriority.Rank>comparing(ranks::get).thenComparing(Comparator.naturalOrder()));
  // The verified Dutra annex is checked even if absent from the catalog source fields.
  urls.remove(OfficialDutraFreeFlow.SOURCE);
  urls.add(0,OfficialDutraFreeFlow.SOURCE);
  return urls.stream().map(URI::create).toList();
 }
 public record Discovery(List<URI> roots,int unresolved){
  public Discovery{roots=List.copyOf(roots);}
 }
 public static List<URI> stateSeeds(NationalTollCatalog.Catalog catalog){
  var seeds=new LinkedHashSet<String>();
  var states=new ArrayList<String>();
  for(String uf:CoveragePriority.PRIMARY)if(catalog.coveredUfs().contains(uf))states.add(uf);
  catalog.coveredUfs().stream().filter(uf->!CoveragePriority.primary(uf)).sorted().forEach(states::add);
  for(String uf:states)for(var lead:ResearchSources.leads(uf)){
   URI u=lead.url();String host=u.getHost();
   if(host!=null&&!host.contains("antt")&&allowed(u))seeds.add(u.toString());
  }
  return seeds.stream().map(URI::create).toList();
 }
 /** Federal discovery is a lead. Ambiguous names remain unresolved. */
 public static Discovery discoverRoots(SourceDiscovery.Page directory,NationalTollCatalog.Catalog catalog){
  var ranks=new LinkedHashMap<String,CoveragePriority.Rank>();
  for(var t:catalog.tolls())if(TollSemantics.active(t)&&!t.concession().isBlank()){
   String name=t.concession().strip();if(NationalPlazaCatalog.norm(name).equals("motiva_riosp"))name="RioSP";
   if(name.length()>=3)ranks.merge(name,CoveragePriority.rank(t),(a,b)->a.compareTo(b)<=0?a:b);
  }
  var matches=SourceDiscovery.concessions(directory,ranks.keySet());
  var roots=new HashMap<URI,CoveragePriority.Rank>();int unresolved=0;
  for(var e:ranks.entrySet()){
   var links=matches.get(e.getKey()).stream().filter(l->l.status()==SourceDiscovery.ContractStatus.UNCONFIRMED).toList();
   if(links.size()!=1){unresolved++;continue;}
   roots.merge(links.get(0).url(),e.getValue(),(a,b)->a.compareTo(b)<=0?a:b);
  }
  var ordered=new ArrayList<>(roots.keySet());
  ordered.sort(Comparator.<URI,CoveragePriority.Rank>comparing(roots::get).thenComparing(URI::toString));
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
