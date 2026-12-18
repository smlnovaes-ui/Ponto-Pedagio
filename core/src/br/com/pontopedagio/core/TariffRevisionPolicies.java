package br.com.pontopedagio.core;

import java.net.URI;
import java.util.*;

/** Reviewed mappings between ANTT plaza numbers and exact local physical records.
 * Additional concessions can be registered here after checking official locations. */
public final class TariffRevisionPolicies {
 private TariffRevisionPolicies(){}
 private static final String BASE=SourceDiscovery.DIRECTORY+"/";
 private static String root(String source){
  if(source.equals(OfficialReviewedTariffs.CRISTAIS))return BASE+"via-cristais";
  if(source.equals(OfficialReviewedTariffs.RIO_MINAS))return BASE+"ecoriominas";
  if(source.equals(OfficialReviewedTariffs.FLUMINENSE))return BASE+"autopista-fluminense";
  if(source.equals(OfficialReviewedTariffs.ECOPONTE))return BASE+"ecoponte";
  return "";
 }
 private static int rioSpNumber(NationalTollCatalog.Toll t){
  String concession=NationalPlazaCatalog.norm(t.concession());
  if(!Set.of("riosp","motiva_riosp").contains(concession)||!t.road().equals("BR-116"))return 0;
  String n=NationalPlazaCatalog.norm(t.name());int km=t.kmMeters();
  if(!t.uf().equals("SP"))return t.uf().equals("RJ")&&km==324800&&Set.of("itatiaia_norte","itatiaia_sul","itatiaia").contains(n)?7:0;
  if(km==204300&&Set.of("aruja_norte","aruja_sul","aruja").contains(n))return 1;
  if(km==204800&&n.equals("aruja_rodoanel"))return 2;
  if(km==180700&&n.equals("guararema_sul")||km==182400&&n.equals("guararema_norte"))return 3;
  if(km==165100&&Set.of("jacarei_norte","jacarei_sul","jacarei").contains(n))return 4;
  if(km==86900&&n.equals("moreira_cesar"))return 6;
  return 0;
 }
 public static List<TariffRevisionLedger.Policy> forCatalog(NationalTollCatalog.Catalog catalog){
  var groups=new TreeMap<String,Map<Integer,List<TariffRevisionLedger.Identity>>>();
  var ranks=new HashMap<String,CoveragePriority.Rank>();
  for(var t:catalog.tolls()){
   if(!TollSemantics.confirmedActive(t)||TollSemantics.kind(t)!=TollSemantics.Kind.PHYSICAL)continue;
   int number=rioSpNumber(t);String root=number>0?BASE+"ccr-rio-sp":"";
   var site=OfficialReviewedTariffs.find(t);
   if(number==0&&site.isPresent()){number=site.get().number();root=root(site.get().source());}
   if(number<=0||root.isBlank())continue;
   ranks.merge(root,CoveragePriority.rank(t),(a,b)->a.compareTo(b)<=0?a:b);
   groups.computeIfAbsent(root,k->new TreeMap<>()).computeIfAbsent(number,k->new ArrayList<>()).add(TariffRevisionLedger.Identity.of(t));
  }
  var out=new ArrayList<TariffRevisionLedger.Policy>();
  groups.forEach((url,plazas)->out.add(new TariffRevisionLedger.Policy(URI.create(url),plazas)));
  out.sort(Comparator.<TariffRevisionLedger.Policy,CoveragePriority.Rank>comparing(p->ranks.get(p.concessionRoot().toString()))
   .thenComparing(p->p.concessionRoot().toString()));
  return List.copyOf(out);
 }
}
