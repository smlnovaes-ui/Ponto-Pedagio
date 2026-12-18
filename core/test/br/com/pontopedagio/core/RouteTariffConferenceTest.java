package br.com.pontopedagio.core;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

/** Synthetic fixtures exercise the same simulator used by the app. */
public final class RouteTariffConferenceTest {
 static final LocalDate DAY=LocalDate.of(2026,12,17);
 static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
 static NationalTollCatalog.Toll toll(String id,int km,String lon,String price,String type){
  return new NationalTollCatalog.Toll(id,id,"Operadora","BR-999","SP","Cidade",km,
   "-23.0000",lon,"Regulador","Ambos",type,"Ativa",
   price==null?Map.of():Map.of("categoria_1",new BigDecimal(price)),DAY.minusDays(1),null,
   NationalTollCatalog.SourceKind.OFFICIAL_ANTT,"https://example.org/act",Instant.parse("2026-12-17T15:00:00Z"));
 }
 static OpenRouting.Geometry geometry(boolean reverse){
  var pts=new ArrayList<>(List.of(new GeoRouteMatcher.Coordinate(-23,-46),
   new GeoRouteMatcher.Coordinate(-23,-46.01),new GeoRouteMatcher.Coordinate(-23,-46.02)));
  if(reverse)Collections.reverse(pts);
  return new OpenRouting.Geometry(pts,2200,120,List.of(new RouteRoadHints.Step(Set.of("BR-999"),"Via",pts,120)));
 }
 static Pesquisador.Evidence evidence(String url,long cents,Pesquisador.Authority authority){
  return new Pesquisador.Evidence("middle","Operadora",RouteTariffConference.CAR,
   Cartografo.Direction.CRESCENTE,DAY.minusDays(1),DAY.plusDays(1),cents,authority,url,"Documento de teste",true,false);
 }
 public static void main(String[] args){
  var catalog=new NationalTollCatalog.Catalog(List.of(toll("first",1000,"-46.0000","5.00","Praça física"),
   toll("middle",2000,"-46.0100","7.00","Praça física"),toll("last",3000,"-46.0200","9.00","Praça física"),
   toll("unlocated",2500,"","3.00","Praça física")),Instant.EPOCH,0,Set.of("SP"));
  var result=RouteTariffConference.inspect(geometry(false),geometry(true),catalog,DAY);
  check(result.legs().size()==2,"dois sentidos");
  for(var leg:result.legs()){
   check(leg.rows().stream().filter(r->r.toll().id().equals("unlocated")).allMatch(r->r.status()==RouteTariffConference.Status.PENDING_PASSAGE),"indício sem cobrança");
   check(leg.fixedTotal().isEmpty(),"bloqueio preservado");
  }
  var withoutLead=new NationalTollCatalog.Catalog(catalog.tolls().subList(0,3),Instant.EPOCH,0,Set.of("SP"));
  var e=List.of(evidence("https://example.org/act",700,Pesquisador.Authority.REGULATOR),
   evidence("https://operator.example/tariff",700,Pesquisador.Authority.CONCESSIONAIRE));
  var checked=RouteTariffConference.inspect(geometry(false),null,withoutLead,DAY,e,Map.of()).legs().get(0);
  check(checked.rows().stream().anyMatch(r->r.toll().id().equals("middle")&&r.status()==RouteTariffConference.Status.CROSS_CHECKED),"duas fontes no trecho");
  check(checked.fixedTotal().orElseThrow().compareTo(new BigDecimal("21.00"))==0,"total motor");
  var conflict=List.of(e.get(0),evidence("https://operator.example/tariff",800,Pesquisador.Authority.CONCESSIONAIRE));
  var bad=RouteTariffConference.inspect(geometry(false),null,withoutLead,DAY,conflict,Map.of()).legs().get(0);
  check(bad.rows().stream().anyMatch(r->r.status()==RouteTariffConference.Status.CONFLICT)&&bad.fixedTotal().isEmpty(),"divergência bloqueia");
  var future=RouteTariffConference.inspect(geometry(false),null,withoutLead,DAY.minusDays(2)).legs().get(0);
  check(future.rows().stream().anyMatch(r->r.status()==RouteTariffConference.Status.PENDING_TARIFF)&&future.fixedTotal().isEmpty(),"vigência");
  System.out.println("Conferência tarifária pelo motor aprovada");
 }
}
