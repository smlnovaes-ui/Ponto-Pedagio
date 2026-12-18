package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.net.URI;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;

public final class TariffReconciliationTest {
 static void check(boolean b,String message){if(!b)throw new AssertionError(message);}
 static final LocalDate DAY=LocalDate.of(2026,11,1);
 static final URI REG=ArtespFreeFlowTables.MOGI_SOURCE, OP=URI.create(ChatGptTollLessons.CNL_OPERATOR);
 static TariffReconciliation.Evidence e(TariffReconciliation.Scope s,TariffReconciliation.Authority a,String p,boolean valid,boolean hold){
  return new TariffReconciliation.Evidence(s,a,new BigDecimal(p),DAY,DAY.plusYears(1),a==TariffReconciliation.Authority.REGULATOR?REG:OP,valid,hold);
 }
 public static void main(String[] args)throws Exception{
  var scope=new TariffReconciliation.Scope("SP","Novo Litoral","SP-088",41190,1,TariffReconciliation.Rule.SECTION,"ambos","Arujá","Estrada da Pedreira");
  var reverse=new TariffReconciliation.Scope("SP","Novo Litoral","SP-088",41190,1,TariffReconciliation.Rule.SECTION,"ambos","Estrada da Pedreira","Arujá");
  var regulator=TariffReconciliation.Authority.REGULATOR;var operator=TariffReconciliation.Authority.OPERATOR;
  var r=e(scope,regulator,"0.60",true,false);var o=e(scope,operator,"0.62",true,false);
  var d=TariffReconciliation.resolve(scope,DAY,List.of(r,o));
  check(d.status()==TariffReconciliation.Status.RESOLVED&&d.full().equals(new BigDecimal("0.60")),"ato prevalece sobre aviso");
  check(TariffReconciliation.resolve(reverse,DAY,List.of(r,o)).status()==TariffReconciliation.Status.PENDING,"sentido distinto");
  check(TariffReconciliation.resolve(scope,DAY.minusDays(1),List.of(r,o)).full()==null,"vigência");
  check(TariffReconciliation.resolve(scope,DAY,List.of(o)).full()==null,"aviso isolado");
  check(TariffReconciliation.resolve(scope,DAY,List.of(r,e(scope,regulator,"0.62",true,false))).status()==TariffReconciliation.Status.PENDING,"atos conflitantes");
  check(TariffReconciliation.resolve(scope,DAY,List.of(r,e(scope,regulator,"0.60",true,true))).status()==TariffReconciliation.Status.SUSPENDED,"suspensão");
  check(TariffReconciliation.resolve(scope,DAY,List.of(e(scope,regulator,"0.60",false,false),o)).full()==null,"OCR não aprova");
  byte[] png=Files.readAllBytes(Path.of("test/fixtures/artesp-815-p2a.png"));
  String html="HOMOLOGA tarifa de pedágio com vigência a partir de 1º de novembro de 2026. Anexo 1: 01/11/2026 a 31/10/2027 "+
   "<img src='data:image/png;base64,"+Base64.getEncoder().encodeToString(png)+"'>";
  String json="{\"id\":\"754262b2-18ad-4435-c322-08df2e3e9a56\",\"title\":\"DELIBERAÇÃO ARTESP Nº 815\",\"firstLevelSectionName\":\"Atos Normativos\",\"content\":\""+html.replace("'","\\'")+"\"}";
  // JSON uses double-quoted strings. Single quotes inside HTML need no escaping.
  json=json.replace("\\'","'");
  var ctx=ArtespFreeFlowTables.context(REG,json.getBytes(StandardCharsets.UTF_8),Instant.now()).orElseThrow();
  var f=ArtespFreeFlowTables.reviewed(ctx,png).orElseThrow();
  check(f.reviewed()&&f.scope()==ArtespFreeFlowTables.Scope.SECTION&&f.full().equals(new BigDecimal("0.60")),"imagem oficial revisada");
  check(ArtespFreeFlowTables.reviewed(ctx,new byte[]{1}).isEmpty(),"imagem alterada");
  String ocr="SP-088 - P2a - Acesso à Estrada da Pedreira (Km 041+190)\nTarifa Cobrança Manual Tarifa AVI\n1 CAT-1 0,602170 0,60 0,57";
  var lead=ArtespFreeFlowTables.candidate(ctx,ocr).orElseThrow();
  check(!lead.reviewed()&&lead.scope()==ArtespFreeFlowTables.Scope.SECTION,"OCR é indício de trecho");
  check(ArtespFreeFlowTables.candidate(ctx,ocr.replace("0,57","0,99")).isEmpty(),"colunas incompatíveis");
  check(ArtespFreeFlowTables.context(URI.create("https://example.com/"),json.getBytes(StandardCharsets.UTF_8),Instant.now()).isEmpty(),"fonte externa");
  System.out.println("Conciliação e anexos tarifários aprovados");
 }
}
