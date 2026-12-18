package br.com.pontopedagio.core;

import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;

public final class AnttLegislationTest {
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 public static void main(String[] args){
  var root=URI.create(SourceDiscovery.DIRECTORY+"/ccr-rio-sp");
  var year=URI.create(root+"/revisoes-e-reajustes/2026");
  var doc=new SourceDiscovery.HistoryLink("Decisão 1053",URI.create(year+"/decisao-1053_4ro_riosp.pdf"),null,true,year);
  var policy=new TariffRevisionLedger.Policy(root,Map.of(6,List.of(new TariffRevisionLedger.Identity("p6","RioSP","BR-116","SP",86900))));
  var source=URI.create("https://anttlegis.antt.gov.br/action/ActionDatalegis.php?acao=abrirTextoAto&cod_menu=8561&cod_modulo=161&link=S&numeroAto=00001053&orgao=SUROD%2FANTT%2FMT&seqAto=000&tipo=DCS&valorAno=2026");
  String html="<title>DECISÃO SUROD Nº 1.053, DE 14 DE AGOSTO DE 2026</title>"+
   "<p>Concessionária do Sistema Rodoviário Rio - São Paulo S.A.</p>"+
   "<p>Esta Decisão entra em vigor à zero hora do dia 01/09/2026.</p>"+
   "<table><tr><th>Categoria</th><th>Tipo</th><th>Eixos</th><th>Rodagem</th><th>Multiplicador</th>"+
   "<th>Praça 6</th><th>Praça 6 FDS [1]</th></tr>"+
   "<tr><td>1</td><td>Automóvel, caminhonete e furgão</td><td>2</td><td>Simples</td><td>1,0</td><td>17,10</td><td>18,10</td></tr></table>";
  var time=Instant.parse("2026-12-18T12:00:00Z");
  var result=AnttLegislation.parse(policy,doc,source,html.getBytes(StandardCharsets.UTF_8),time).orElseThrow();
  check(result.effective().equals(LocalDate.parse("2026-09-01")),"vigência explícita");
  check(result.rows().size()==1&&result.rows().get(0).cents()==1710,"categoria integral sem FDS");
  for(String invalid:List.of(html.replace("1.053","1.054"),html.replace("Rio - São Paulo","Outra Concessão"),
   html.replace("01/09/2026","data desconhecida"),
   html+"<p>Esta Decisão entra em vigor em 02/09/2026.</p>"))
   check(AnttLegislation.parse(policy,doc,source,invalid.getBytes(StandardCharsets.UTF_8),time).isEmpty(),"ato ambíguo rejeitado");
  check(AnttLegislation.parse(policy,doc,URI.create("https://example.org/"),html.getBytes(StandardCharsets.UTF_8),time).isEmpty(),"origem rejeitada");
  System.out.println("Leitura de atos textuais ANTT aprovada");
 }
}
