package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

/** Siga Fácil replaces the two physical tolls from 1 December 2026. */
public final class OfficialAnchietaImigrantesCatalog {
 private OfficialAnchietaImigrantesCatalog(){}
 public static final String SOURCE="https://www.ecoviasimigrantes.com.br/servicos/tarifas-pedagio";
 private static final LocalDate START=LocalDate.of(2026,12,1);
 // Date of the source verification. A later date requires renewed tariff evidence.
 private static final Instant VERIFIED=Instant.parse("2026-12-17T16:00:00Z");
 public static final String MAP_SOURCE="https://www.google.com/maps/d/viewer?mid=1DTMOGD_YuAebNnVy9ZfFOeCsPAbB8ZE";
 private record Site(String road,int km,String direction,String latitude,String longitude){}
 // The government Siga Fácil map locates Anchieta and the southbound Imigrantes portal.
 // The northbound Imigrantes location remains unconfirmed geographically.
 private static final List<Site> SITES=List.of(new Site("SP-150",33000,"Litoral","-23.8018847","-46.510369"),
  new Site("SP-150",33000,"Capital","-23.8018847","-46.510369"),
  new Site("SP-160",29300,"Litoral","-23.7915269","-46.5953399"),new Site("SP-160",37300,"Capital","",""));

 /** The government map positions are approximate. At these sites the coast lies south/east. */
 public static boolean matchesDirection(OpenRouting.Geometry geometry,NationalTollCatalog.Toll toll){
  if(!toll.id().startsWith("ecovias-siga-facil-2026-"))return true;
  try{
   var target=new GeoRouteMatcher.Coordinate(Double.parseDouble(toll.latitude()),Double.parseDouble(toll.longitude()));
   double best=Double.POSITIVE_INFINITY,lat=0,lon=0;
   var points=geometry.points();
   for(int i=1;i<points.size();i++){
    var a=points.get(i-1);var b=points.get(i);
    double dx=GeoRouteMatcher.x(a,b),dy=GeoRouteMatcher.y(a,b),len2=dx*dx+dy*dy;
    if(len2<1||len2>100000000)continue;
    double x=GeoRouteMatcher.x(a,target),y=GeoRouteMatcher.y(a,target);
    double u=Math.max(0,Math.min(1,(x*dx+y*dy)/len2)),off=Math.hypot(x-u*dx,y-u*dy);
    if(off<best){best=off;lat=b.lat()-a.lat();lon=b.lon()-a.lon();}
   }
   if(best>150)return false;
   boolean litoral=Math.abs(lat)>0.00001?lat<0:lon>0;
   return litoral?toll.direction().equals("Litoral"):toll.direction().equals("Capital");
  }catch(RuntimeException ex){return false;}
 }

 public static NationalTollCatalog.Catalog apply(NationalTollCatalog.Catalog catalog){
  Objects.requireNonNull(catalog);var rows=new ArrayList<NationalTollCatalog.Toll>();
  var ids=new HashSet<String>();
  for(var t:catalog.tolls()){
   if(t.id().startsWith("ecovias-siga-facil-2026-"))continue;
   String name=NationalPlazaCatalog.norm(t.name());
   boolean replaced=t.uf().equals("SP")&&TollSemantics.kind(t)==TollSemantics.Kind.PHYSICAL&&
    ((t.road().equals("SP-150")&&t.kmMeters()==31106&&name.contains("riacho_grande"))||
     (t.road().equals("SP-160")&&t.kmMeters()==32381&&name.contains("piratininga")));
   if(replaced){
    t=new NationalTollCatalog.Toll(t.id(),t.name(),t.concession(),t.road(),t.uf(),t.municipality(),t.kmMeters(),t.latitude(),t.longitude(),
     t.regulator(),t.direction(),t.type(),"Inativa",t.tariffs(),t.validFrom(),START.minusDays(1),t.sourceKind(),t.sourceUrl(),t.retrievedAt());
   }
   rows.add(t);ids.add(t.id());
  }
  for(var s:SITES){
   String id="ecovias-siga-facil-2026-"+s.road()+"-"+s.direction();
   if(!ids.add(id))continue;
   // Government map positions are approximate. The operator provides the tariff and directions.
   rows.add(new NationalTollCatalog.Toll(id,"Siga Fácil km "+(s.km()%1000==0?Integer.toString(s.km()/1000):String.format(Locale.ROOT,"%d+%03d",s.km()/1000,s.km()%1000))+" sentido "+s.direction(),"Ecovias Imigrantes",
    s.road(),"SP","",s.km(),s.latitude(),s.longitude(),"ARTESP",s.direction(),"Free Flow","Ativa",Map.of("categoria_1",new BigDecimal("20.30")),
    START,null,NationalTollCatalog.SourceKind.OFFICIAL_OPERATOR,SOURCE,VERIFIED));
  }
  return new NationalTollCatalog.Catalog(rows,catalog.retrievedAt(),catalog.rejected(),catalog.coveredUfs());
 }
}
