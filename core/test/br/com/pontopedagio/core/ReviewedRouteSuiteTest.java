package br.com.pontopedagio.core;
import java.util.*;

public class ReviewedRouteSuiteTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 static void rejects(String s){try{ReviewedRouteSuite.parse(s);throw new AssertionError();}catch(IllegalArgumentException expected){}}
 public static void main(String[] args){
  String h=ReviewedRouteSuite.HEADER+"\n";
  check(ReviewedRouteSuite.parse(h).isEmpty());
  String row=String.join("\t",List.of("case","Lorena/SP","São Paulo/SP","2026-12-18","a".repeat(64),
   "A,B","12.50","true","https://github.com/smlnovaes-ui/Ponto-Pedagio/blob/"+"b".repeat(40)+"/docs/evidence.json","producer","reviewer"));
  check(ReviewedRouteSuite.parse(h+row).size()==1);
  rejects(h+row+"\n"+row);rejects(h+row.replace("reviewer","producer"));
  var refs=ReviewedRouteSuite.parse(h+row);
  var result=ReviewedRouteSuite.run(refs,path->"# vazio",new NationalTollCatalog.Catalog(List.of(),java.time.Instant.EPOCH,0,Set.of()));
  check(result.passed()==0&&result.checks().size()==1);
  System.out.println("Referências revisadas · validação de contrato e geometria aprovada");
 }
}
