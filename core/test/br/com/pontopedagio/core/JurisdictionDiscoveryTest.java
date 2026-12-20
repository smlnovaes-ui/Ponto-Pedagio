package br.com.pontopedagio.core;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;
import com.sun.net.httpserver.HttpServer;

public class JurisdictionDiscoveryTest {
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 static final URI A=URI.create("https://www.gov.br/estado/ato-a");
 static final URI B=URI.create("https://agencia.gov.br/ato-b");
 static final JurisdictionDiscovery.Segment S=new JurisdictionDiscovery.Segment("BR-116","SP",123500,LocalDate.of(2026,12,20));
 public static void main(String[] args)throws Exception{
  String first="BR-116/SP km 120 ao km 130; Fiscalização: Agência A; Concessionária: Operadora A; contrato de concessão; vigência 2026";
  String second="BR 116/SP km 123,5; Fiscalização: Agência B; Concessionária: Operadora B; tarifa de pedágio";
  check(JurisdictionDiscovery.inspect(S,A,first).size()==1,"intervalo");
  check(JurisdictionDiscovery.inspect(S,A,second).size()==1,"rodovia sem hífen");
  check(JurisdictionDiscovery.inspect(S,A,first.replace("SP","RJ")).isEmpty(),"UF divergente");
  check(JurisdictionDiscovery.inspect(S,A,first.replace("130","122")).isEmpty(),"km fora");
  check(JurisdictionDiscovery.inspect(S,URI.create("https://gov.br.evil.example/a"),first).isEmpty(),"origem falsa");
  check(JurisdictionDiscovery.inspect(S,A,"<p>BR-116/SP km 123,5 é fiscalizado pela ANTT.</p>").size()==1,"prosa");
  var queries=new ArrayList<String>();
  var result=JurisdictionDiscovery.discover(S,q->{
   queries.add(q);
   if(queries.size()==1)throw new IOException("indisponível");
   if(q.contains("Operadora A"))return List.of(new JurisdictionDiscovery.Hit(B,"Tarifa"));
   return List.of(new JurisdictionDiscovery.Hit(URI.create("https://evil.example/a"),"falso"),
    new JurisdictionDiscovery.Hit(A,"Contrato"));
  },u->u.equals(A)?first:second,5,4);
  check(result.status()==JurisdictionDiscovery.Status.CONFLICT,"conflito preservado");
  check(queries.stream().anyMatch(q->q.contains("Operadora A")),"busca pelo operador");
  check(result.documents().size()==2,"documentos candidatos");
  check(result.attempts().stream().anyMatch(a->a.contains("indisponível")),"falha registrada");
  var none=JurisdictionDiscovery.discover(S,q->List.of(new JurisdictionDiscovery.Hit(A,"notícia")),
   u->"BR-116/SP km 123,5 notícia sem responsável",2,2);
  check(none.status()==JurisdictionDiscovery.Status.UNRESOLVED,"sem atribuição por título");
  check(!JurisdictionDiscovery.official(URI.create("http://www.gov.br/a")),"HTTPS obrigatório");
  check(!JurisdictionDiscovery.official(URI.create("https://www.gov.br@evil.example/a")),"userinfo");
  String old=first+"; vigência de 01/01/2020 a 31/12/2024";
  String current=second+"; vigência de 01/01/2025 a 31/12/2027; tarifa integral de automóvel R$ 12,34";
  var changed=JurisdictionDiscovery.discover(S,q->List.of(new JurisdictionDiscovery.Hit(A,"antiga"),
    new JurisdictionDiscovery.Hit(B,"nova")),u->u.equals(A)?old:current,2,4);
  check(changed.status()==JurisdictionDiscovery.Status.CANDIDATES,"períodos distintos");
  check(changed.evidence().get(0).period()==JurisdictionDiscovery.Period.OUTSIDE_EXPLICIT_RANGE,"ato antigo");
  check(changed.evidence().get(1).period()==JurisdictionDiscovery.Period.WITHIN_EXPLICIT_RANGE,"ato vigente candidato");
  check(changed.prices().size()==1&&changed.prices().get(0).amount().toPlainString().equals("12.34"),"tarifa candidata");
  URI operator=URI.create("https://operadora.example/tarifas");
  var linked=JurisdictionDiscovery.discover(S,q->List.of(new JurisdictionDiscovery.Hit(A,"ato")),
   u->u.equals(A)?first+" <a href='https://operadora.example/tarifas'>Site oficial da concessionária</a>":
    "BR-116/SP km 123,5; tarifa integral de automóvel R$ 18,90",3,4);
  check(linked.prices().size()==1&&linked.prices().get(0).linkedFrom().equals(A)&&
    linked.prices().get(0).source().equals(operator),"tarifa da operadora com origem vinculada");
  var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  server.createContext("/search",ex->{
   check(ex.getRequestURI().getQuery().contains("format=json"),"formato");
   byte[] b=("{\"results\":[{\"url\":\"https://www.gov.br/estado/ato-a\",\"title\":\"A\"},"+
     "{\"url\":\"https://evil.example/a\",\"title\":\"B\"}]}").getBytes(StandardCharsets.UTF_8);
   ex.sendResponseHeaders(200,b.length);try(var out=ex.getResponseBody()){out.write(b);}
  });
  server.start();
  try{
   var searx=new JurisdictionDiscovery.Searx(URI.create("http://127.0.0.1:"+server.getAddress().getPort()));
   check(searx.search("BR-116 SP km 123,5").size()==1,"adaptador HTTP JSON");
  }finally{server.stop(0);}
  try{new JurisdictionDiscovery.Searx(URI.create("http://example.com"));throw new AssertionError("HTTP remoto");}
  catch(IllegalArgumentException expected){}
  System.out.println("Pesquisa de jurisdição: testes aprovados");
 }
}
