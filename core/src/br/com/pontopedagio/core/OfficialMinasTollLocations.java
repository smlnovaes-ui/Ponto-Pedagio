package br.com.pontopedagio.core;

import java.util.*;

/** Official location evidence for Fernão Dias and EPR Sul de Minas. */
public final class OfficialMinasTollLocations {
 private OfficialMinasTollLocations(){}
 public static final String ANTT="https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/motiva-minas-sp/localizacao-das-pracas-de-pedagio";
 public static final String EPR="https://artemig.mg.gov.br/wp-content/uploads/2025/10/01_Termo_Aditivo_Lote-2.pdf#page=4";
 public record Site(String id,String road,int km,String lat,String lon,String direction,String source){}
 private static final List<Site> SITES=List.of(
  new Site("fernao-p1n","BR-381",65700,"-23.322298","-46.581097","Decrescente",ANTT),
  new Site("fernao-p1s","BR-381",66600,"-23.330558","-46.578337","Crescente",ANTT),
  new Site("fernao-p2","BR-381",7300,"-22.908685","-46.424877","Crescente e Decrescente",ANTT),
  new Site("fernao-p3","BR-381",900900,"-22.628487","-46.077890","Crescente e Decrescente",ANTT),
  new Site("fernao-p4","BR-381",805200,"-21.970441","-45.631188","Crescente e Decrescente",ANTT),
  new Site("fernao-p5","BR-381",735500,"-21.545700","-45.240203","Crescente e Decrescente",ANTT),
  new Site("fernao-p6","BR-381",658300,"-21.000367","-44.966967","Crescente e Decrescente",ANTT),
  new Site("fernao-p7","BR-381",597700,"-20.591486","-44.701506","Crescente e Decrescente",ANTT),
  new Site("fernao-p8","BR-381",545900,"-20.268346","-44.423711","Crescente e Decrescente",ANTT),
  new Site("eprsm-pp01","BR-459",40550,"-21.98233333","-46.33011111","Crescente e Decrescente",EPR),
  new Site("eprsm-pp02","BR-459",80960,"-22.15911111","-46.10636111","Crescente e Decrescente",EPR),
  new Site("eprsm-pp03","BR-459",116950,"-22.25471944","-45.82253333","Crescente e Decrescente",EPR)
 );
 public static Optional<Site> find(NationalTollCatalog.Toll t){
  String concession=NationalPlazaCatalog.norm(t.concession());
  if(!concession.contains("motiva_minas")&&!concession.contains("epr_sul_de_minas"))return Optional.empty();
  var matches=SITES.stream().filter(s->{
   boolean sp=Set.of("fernao-p1n","fernao-p1s","fernao-p2").contains(s.id());
   boolean motiva=s.id().startsWith("fernao-");
   return t.uf().equals(sp?"SP":"MG")&&concession.equals(motiva?"motiva_minas_sp":"epr_sul_de_minas")&&
    s.road().equals(t.road())&&s.km()==t.kmMeters()&&
    (s.id().equals(t.id())||NationalPlazaCatalog.norm(t.name()).equals(NationalPlazaCatalog.norm(MINAS_NAMES.getOrDefault(s.id(),""))));
  }).toList();
  return matches.size()==1?Optional.of(matches.get(0)):Optional.empty();
 }
 private static final Map<String,String> MINAS_NAMES=Map.ofEntries(
  Map.entry("fernao-p1n","1 Norte (Mairiporã)"),Map.entry("fernao-p1s","1 Sul (Mairiporã)"),
  Map.entry("fernao-p2","2 (Vargem)"),Map.entry("fernao-p3","3 (Cambuí)"),
  Map.entry("fernao-p4","4 (São Gonçalo)"),Map.entry("fernao-p5","5 (Carmo da Cachoeira)"),
  Map.entry("fernao-p6","6 (Santo Antônio do Amparo)"),Map.entry("fernao-p7","7 (Carmópolis de Minas)"),
  Map.entry("fernao-p8","8 (Itatiaiuçu)"),Map.entry("eprsm-pp01","Caldas"),
  Map.entry("eprsm-pp02","Senador José Bento"),Map.entry("eprsm-pp03","Santa Rita do Sapucaí"));
 public static NationalTollCatalog.Catalog apply(NationalTollCatalog.Catalog c){
  var rows=new ArrayList<NationalTollCatalog.Toll>();
  for(var t:c.tolls()){
   var site=find(t);if(site.isPresent()&&TollSemantics.active(t)){
    var s=site.get();t=new NationalTollCatalog.Toll(t.id(),t.name(),t.concession(),t.road(),t.uf(),t.municipality(),t.kmMeters(),
     s.lat(),s.lon(),t.regulator(),s.direction(),t.type(),t.status(),t.tariffs(),t.validFrom(),t.validTo(),t.sourceKind(),t.sourceUrl(),t.retrievedAt());
   }rows.add(t);
  }
  return new NationalTollCatalog.Catalog(rows,c.retrievedAt(),c.rejected(),c.coveredUfs());
 }
 private static double distanceToStep(RouteRoadHints.Step step,Site site){
  var p=new GeoRouteMatcher.Coordinate(Double.parseDouble(site.lat()),Double.parseDouble(site.lon()));double best=Double.POSITIVE_INFINITY;
  var pts=step.geometry();for(int i=1;i<pts.size();i++){
   var a=pts.get(i-1);var b=pts.get(i);double dx=GeoRouteMatcher.x(a,b),dy=GeoRouteMatcher.y(a,b),len=Math.hypot(dx,dy);
   if(len==0||len>10000)continue;
   double x=GeoRouteMatcher.x(a,p),y=GeoRouteMatcher.y(a,p),f=Math.max(0,Math.min(1,(x*dx+y*dy)/(len*len)));
   best=Math.min(best,Math.hypot(x-f*dx,y-f*dy));
  }return best;
 }
 /** Long navigation maneuvers can retain an earlier road label. Require multiple
  * official sites and an adjacent named road before accepting that maneuver. */
 public static boolean corroboratedStep(OpenRouting.Geometry g,NationalTollCatalog.Toll toll){
  var site=find(toll);if(site.isEmpty()||!g.roads().contains(toll.road()))return false;
  try{
   if(Double.parseDouble(toll.latitude().replace(',','.'))!=Double.parseDouble(site.get().lat())||
      Double.parseDouble(toll.longitude().replace(',','.'))!=Double.parseDouble(site.get().lon()))return false;
  }catch(NumberFormatException ex){return false;}
  var steps=g.steps();for(int i=0;i<steps.size();i++){
   var step=steps.get(i);if(distanceToStep(step,site.get())>75)continue;
   boolean adjacent=false;
   for(int j=Math.max(0,i-2);j<=Math.min(steps.size()-1,i+2);j++)if(steps.get(j).roads().contains(toll.road()))adjacent=true;
   if(!adjacent)continue;
   boolean second=SITES.stream().anyMatch(s->s.road().equals(toll.road())&&Math.abs(s.km()-site.get().km())>=10000&&distanceToStep(step,s)<=75);
   if(second)return true;
  }return false;
 }
}
