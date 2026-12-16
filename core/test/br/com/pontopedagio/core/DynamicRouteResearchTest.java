package br.com.pontopedagio.core;

import java.net.URI;
import java.time.*;
import java.util.*;

/** Verifies that route research is driven by geometry, not destination names. */
public class DynamicRouteResearchTest {
 static int checks;
 static void ok(boolean value){if(!value)throw new AssertionError("check "+checks);checks++;}

 public static void main(String[] args){
  var now=Instant.parse("2026-12-16T00:00:00Z");
  var first=new NationalPlazaCatalog.Plaza("fixture","Praça Alfa","BR-116","SP",10000,"Cidade Alfa","dupla","ambos",NationalPlazaCatalog.Status.ACTIVE,null,2026,"-23","-46.01",now);
  var second=new NationalPlazaCatalog.Plaza("fixture","Praça Beta","BR-116","SP",11000,"Cidade Beta","dupla","ambos",NationalPlazaCatalog.Status.ACTIVE,null,2026,"-23","-45.99",now);
  var catalog=new NationalPlazaCatalog.Catalog(List.of(first,second),0,now);
  var a=new GeoRouteMatcher.Coordinate(-23,-46.02);var b=new GeoRouteMatcher.Coordinate(-23,-45.98);
  var geometry=new OpenRouting.Geometry(List.of(a,b),4100,200);
  var revision=7L;
  var trip=new RouteWorkflow.RoundTrip(
   new RouteWorkflow.Outcome(revision,RouteWorkflow.Status.ROUTE_CANDIDATES,List.of(geometry),"ida"),
   new RouteWorkflow.Outcome(revision,RouteWorkflow.Status.ROUTE_CANDIDATES,List.of(geometry),"volta"));
  var provider=new StatementInvestigation.Provider(){
   public NationalPlazaCatalog.Catalog catalog(){return catalog;}
   public SourceDiscovery.Page directory(){return new SourceDiscovery.Page(URI.create(SourceDiscovery.DIRECTORY),now,"<html></html>");}
   public SourceDiscovery.Page concession(SourceDiscovery.Link link){return new SourceDiscovery.Page(link.url(),now,"<html></html>");}
  };
  var tariffs=(TariffInvestigation.Provider)link->new SourceDiscovery.Page(link.url(),now,"<html></html>");
  var result=RouteInvestigation.investigate(trip,revision,LocalDate.of(2026,12,16),catalog,provider,tariffs);
  ok(result.outbound().size()==1);ok(result.inbound().size()==1);
  ok(result.outbound().get(0).leg().label().equals("Ida"));ok(result.inbound().get(0).leg().label().equals("Retorno"));
  ok(result.outbound().get(0).leg().plazas().stream().map(c->c.plaza().name()).toList().equals(List.of("Praça Alfa","Praça Beta")));
  ok(result.inbound().get(0).leg().plazas().size()==2);
  var stale=RouteInvestigation.investigate(trip,revision+1,LocalDate.of(2026,12,16),catalog,provider,tariffs);
  ok(stale.outbound().isEmpty()&&stale.inbound().isEmpty());
  System.out.println(checks+" verificações de pesquisa dinâmica para qualquer destino aprovadas");
 }
}
