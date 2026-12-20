package br.com.pontopedagio.core;
import java.math.BigDecimal;
import java.net.URI;
import java.time.*;
import java.util.*;

public final class ResearchTariffIntegrationTest {
 static final LocalDate DAY=LocalDate.of(2026,12,20);
 static final URI GOV=URI.create("https://anttlegis.antt.gov.br/ato"), OP=URI.create("https://operadora.example/tarifa");
 static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
 static NationalTollCatalog.Toll toll(String id,int km,String lon,boolean price){
  return new NationalTollCatalog.Toll(id,id,"Operadora","BR-999","SP","Cidade",km,"-23.0000",lon,
   "ANTT","Ambos","Praça física","Ativa",price?Map.of("categoria_1",new BigDecimal("5.00")):Map.of(),
   price?DAY.minusMonths(1):null,null,price?NationalTollCatalog.SourceKind.OFFICIAL_ANTT:NationalTollCatalog.SourceKind.AUXILIARY,
   price?GOV.toString():"",price?Instant.parse("2026-12-01T12:00:00Z"):Instant.EPOCH);
 }
 static OpenRouting.Geometry geometry(boolean reverse){
  var p=new ArrayList<>(List.of(new GeoRouteMatcher.Coordinate(-23,-46),new GeoRouteMatcher.Coordinate(-23,-46.01),
   new GeoRouteMatcher.Coordinate(-23,-46.02)));
  if(reverse)Collections.reverse(p);
  return new OpenRouting.Geometry(p,2200,120,List.of(new RouteRoadHints.Step(Set.of("BR-999"),"BR-999",p,120)));
 }
 static AdaptiveTollResearch.Result findings(String direction,String operatorPrice){
  String row="Praça Middle BR-999/SP km 2 tarifa integral de automóvel "+direction+" R$ 12,34";
  String doc="<p>Operadora vigente a partir de 01/12/2026</p><p>"+row+"</p>"+
   "<a href='https://operadora.example/tarifa'>Site oficial da concessionária</a>";
  return AdaptiveTollResearch.investigate(toll("Middle",2000,"-46.0100",false),DAY,
   q->List.of(new JurisdictionDiscovery.Hit(GOV,"Ato")),u->u.equals(GOV)?doc:doc.replace("12,34",operatorPrice),2,4);
 }
 public static void main(String[] args){
  var catalog=new NationalTollCatalog.Catalog(List.of(toll("First",1000,"-46.0000",true),
   toll("Middle",2000,"-46.0100",false),toll("Last",3000,"-46.0200",true)),Instant.EPOCH,0,Set.of("SP"));
  var found=findings("crescente","12,34");
  check(found.status()==AdaptiveTollResearch.Status.CORROBORATED,"pesquisa");
  var forward=ResearchTariffIntegration.apply(geometry(false),catalog,DAY,Map.of("Middle",found));
  check(forward.applied().contains("Middle"),"tarifa validada aplicada");
  check(TollRouteSimulator.simulate(geometry(false),forward.catalog(),DAY).physicalTotal().compareTo(new BigDecimal("22.34"))==0,"total do motor");
  check(ResearchTariffIntegration.apply(geometry(true),catalog,DAY,Map.of("Middle",found)).applied().isEmpty(),"sentido inverso");
  check(ResearchTariffIntegration.apply(geometry(false),catalog,DAY,Map.of("Middle",findings("crescente","14,00"))).applied().isEmpty(),"conflito");
  check(ResearchTariffIntegration.apply(geometry(false),catalog,DAY.minusDays(30),Map.of("Middle",found)).applied().isEmpty(),"vigência");
  check(ResearchTariffIntegration.apply(geometry(false),catalog,DAY,Map.of("Middle",findings("","12,34"))).applied().isEmpty(),"sentido ausente");
  var fake=new AdaptiveTollResearch.Result(AdaptiveTollResearch.Status.CORROBORATED,
   List.of(new AdaptiveTollResearch.Finding(URI.create("https://outro.gov.br/a"),null,new BigDecimal("12.34"),DAY.minusDays(1),null,
    "Middle BR-999/SP km 2 automóvel crescente R$ 12,34"),
    new AdaptiveTollResearch.Finding(OP,URI.create("https://outro.gov.br/a"),new BigDecimal("12.34"),DAY.minusDays(1),null,
    "Middle BR-999/SP km 2 automóvel crescente R$ 12,34")),List.of());
  check(ResearchTariffIntegration.apply(geometry(false),catalog,DAY,Map.of("Middle",fake)).applied().isEmpty(),"regulador incorreto");
  System.out.println("Integração tarifária validada");
 }
}
