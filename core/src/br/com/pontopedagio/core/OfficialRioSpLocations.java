package br.com.pontopedagio.core;

import java.util.*;

/** Reconciles RioSP location aliases against the ANTT PER. Tariff history stays on the original IDs. */
public final class OfficialRioSpLocations {
 private OfficialRioSpLocations(){}
 public static final String SOURCE="https://portal.antt.gov.br/documents/498202/0/Voto%2BDFR%2B011-2021.pdf/3b2d4a70-08d0-c764-78a9-97f9b0763216?t=1629230727417#page=7";
 public static final String KM_SOURCE="https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/ccr-rio-sp/localizacao-das-pracas-de-pedagio";
 private static boolean rioSp(NationalTollCatalog.Toll t){
  return t.road().equals("BR-116")&&NationalPlazaCatalog.norm(t.concession()).replace("_","").equals("riosp")&&
   TollSemantics.confirmedActive(t)&&TollSemantics.kind(t)==TollSemantics.Kind.PHYSICAL;
 }
 private static boolean itatiaiaAlias(NationalTollCatalog.Toll t){
  return rioSp(t)&&t.uf().equals("RJ")&&(t.kmMeters()==324800||t.kmMeters()==317500)&&
   Set.of("itatiaia_norte","itatiaia_sul","itatiaia").contains(NationalPlazaCatalog.norm(t.name()));
 }
 public static boolean hasLocation(NationalTollCatalog.Toll t){
  return itatiaiaAlias(t)&&t.kmMeters()==317500&&t.latitude().equals("-22.49488889")&&t.longitude().equals("-44.56963056");
 }
 public static NationalTollCatalog.Catalog apply(NationalTollCatalog.Catalog catalog){
  var aliases=catalog.tolls().stream().filter(OfficialRioSpLocations::itatiaiaAlias).toList();
  // The old directional aliases must agree before they can share the bidirectional site.
  if(aliases.isEmpty()||aliases.stream().anyMatch(t->!t.tariffs().equals(aliases.get(0).tariffs())||
   !Objects.equals(t.validFrom(),aliases.get(0).validFrom())||!Objects.equals(t.validTo(),aliases.get(0).validTo())||
   !t.revisions().equals(aliases.get(0).revisions())||!t.holds().equals(aliases.get(0).holds())))return catalog;
  var rows=new ArrayList<NationalTollCatalog.Toll>();
  for(var t:catalog.tolls()){
   if(itatiaiaAlias(t))t=new NationalTollCatalog.Toll(t.id(),t.name(),t.concession(),t.road(),t.uf(),t.municipality(),
    317500,"-22.49488889","-44.56963056",t.regulator(),"Crescente e Decrescente",t.type(),t.status(),
    t.tariffs(),t.validFrom(),t.validTo(),t.sourceKind(),t.sourceUrl(),t.retrievedAt(),t.revisions(),t.holds());
   rows.add(t);
  }
  return new NationalTollCatalog.Catalog(rows,catalog.retrievedAt(),catalog.rejected(),catalog.coveredUfs());
 }
 /** Recheck separately stored tariff revisions after the Android repository attaches its ledger. */
 public static boolean tariffsAgreeAt(NationalTollCatalog.Catalog catalog,java.time.LocalDate day){
  var sites=catalog.tolls().stream().filter(OfficialRioSpLocations::hasLocation).toList();
  if(sites.size()<2)return true;
  var first=sites.get(0);var price=first.verifiedTariff(1,day);
  for(var t:sites){
   var other=t.verifiedTariff(1,day);
   if(first.at(day).carExempt()!=t.at(day).carExempt()||
      (price==null?other!=null:other==null||price.compareTo(other)!=0))return false;
  }
  return true;
 }
 /** Geographic search areas only. Never used to charge a toll. The ANTT PER gives
  * the principal sites; the operator identifies nearby access cabins at Arujá and Jacareí.
  * A generous 25 km search area retains uncertainty near those sites. */
 public static Optional<GeoRouteMatcher.Coordinate> searchAnchor(NationalTollCatalog.Toll t){
  if(!rioSp(t)||!t.uf().equals("SP"))return Optional.empty();
  String name=NationalPlazaCatalog.norm(t.name());
  if(name.startsWith("aruja")&&Set.of(204300,204800).contains(t.kmMeters()))
   return Optional.of(dms(23,24,47.12,46,21,39.20));
  if(name.startsWith("guararema")&&Set.of(180700,182400).contains(t.kmMeters()))
   return Optional.of(dms(23,20,47.22,46,9,53.61));
  if(name.startsWith("jacarei")&&t.kmMeters()==165100)
   return Optional.of(dms(23,17,47.45,46,0,27.14));
  return Optional.empty();
 }
 private static GeoRouteMatcher.Coordinate dms(int a,int b,double c,int d,int e,double f){
  return new GeoRouteMatcher.Coordinate(-(a+b/60d+c/3600d),-(d+e/60d+f/3600d));
 }
 /** Distance to the polyline, used only to reject clearly remote search leads. */
 static double distanceToRoute(OpenRouting.Geometry geometry,GeoRouteMatcher.Coordinate point){
  double best=Double.POSITIVE_INFINITY;var pts=geometry.points();
  for(int i=1;i<pts.size();i++){
   var a=pts.get(i-1);var b=pts.get(i);double dx=GeoRouteMatcher.x(a,b),dy=GeoRouteMatcher.y(a,b),len=dx*dx+dy*dy;
   if(len==0||len>100_000_000d)continue;
   double x=GeoRouteMatcher.x(a,point),y=GeoRouteMatcher.y(a,point);
   double t=Math.max(0,Math.min(1,(x*dx+y*dy)/len));
   best=Math.min(best,Math.hypot(x-t*dx,y-t*dy));
  }
  return best;
 }
 public static boolean possiblyNear(OpenRouting.Geometry geometry,NationalTollCatalog.Toll t){
  var anchor=searchAnchor(t);
  return anchor.isEmpty()||distanceToRoute(geometry,anchor.get())<=25000d;
 }
}
