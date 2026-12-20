package br.com.pontopedagio.core;
import java.net.URI;
import java.time.*;
import java.util.*;

public class AdaptiveTollResearchTest {
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 static final URI GOV=URI.create("https://agencia.gov.br/ato"), OP=URI.create("https://operadora.example/tarifas");
 static final LocalDate DAY=LocalDate.of(2026,12,20);
 static final NationalTollCatalog.Toll T=new NationalTollCatalog.Toll("p1","Praça Alfa","Operadora Alfa","BR-116","SP",
  "Cidade",123500,"","","ANTT","Ambos","Cabine","Ativo",Map.of(),null,null,
  NationalTollCatalog.SourceKind.AUXILIARY,"",Instant.EPOCH);
 static String doc(String amount){return "<p>Operadora Alfa. Vigente a partir de 01/09/2026</p>"+
  "<p>Praça Alfa BR-116/SP km 123,5 tarifa integral de automóvel R$ "+amount+"</p>"+
  "<a href='https://operadora.example/tarifas'>Site oficial da concessionária</a>";}
 public static void main(String[] args){
  var queries=new ArrayList<String>();
  var result=AdaptiveTollResearch.investigate(T,DAY,q->{queries.add(q);return List.of(new JurisdictionDiscovery.Hit(GOV,"ato"));},
   u->doc("12,34"),3,6);
  check(result.status()==AdaptiveTollResearch.Status.CORROBORATED,"fontes independentes");
  check(result.findings().size()==2&&!queries.isEmpty(),"busca e vínculo");
  var conflict=AdaptiveTollResearch.investigate(T,DAY,q->List.of(new JurisdictionDiscovery.Hit(GOV,"ato")),
   u->doc(u.equals(GOV)?"12,34":"15,00"),2,4);
  check(conflict.status()==AdaptiveTollResearch.Status.CONFLICT,"divergência");
  check(AdaptiveTollResearch.extract(T,DAY,GOV,null,doc("12,34").replace("123,5","123,6")).isEmpty(),"km diferente");
  check(AdaptiveTollResearch.extract(T,DAY,GOV,null,doc("12,34").replace("01/09/2026","01/01/2027")).isEmpty(),"vigência futura");
  check(AdaptiveTollResearch.extract(T,DAY,GOV,null,doc("12,34").replace("integral","com desconto")).isEmpty(),"desconto");
  String table="<p>Vigente a partir de 01/09/2026</p><table><tr><th>Praça</th><th>Rodovia</th><th>KM</th><th>Categoria 1</th></tr>"+
   "<tr><td>Praça Alfa</td><td>BR-116/SP</td><td>123+500</td><td>12,34</td></tr></table>";
  check(!AdaptiveTollResearch.extract(T,DAY,GOV,null,table).isEmpty(),"tabela com cabeçalho");
  String locations="<table><tr><th>Praça de pedágio</th><th>Rodovia</th><th>UF</th><th>KM</th></tr>"+
   "<tr><td>Praça Alfa</td><td>BR-116</td><td>SP</td><td>123+500</td></tr></table>";
  check(AdaptiveTollResearch.locations(GOV,locations,"BR-116").get(0).kmMeters()==123500,"localização");
  check(AdaptiveTollResearch.locations(GOV,locations,"BR-101").isEmpty(),"rodovia diferente");
  check(AdaptiveTollResearch.discoverLocations(Set.of("BR-116"),DAY,
   q->List.of(new JurisdictionDiscovery.Hit(GOV,"localização")),u->locations).size()==1,"descoberta sem catálogo");
  var failed=AdaptiveTollResearch.investigate(T,DAY,q->{throw new java.io.IOException();},u->"",2,4);
  check(failed.status()==AdaptiveTollResearch.Status.UNRESOLVED&&!failed.attempts().isEmpty(),"falha registrada");
  System.out.println("Pesquisa adaptativa: testes aprovados");
 }
}
