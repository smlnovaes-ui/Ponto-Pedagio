package br.com.pontopedagio.core;
import java.net.URI;
import java.math.BigDecimal;
import java.util.*;
public final class StateFreeFlowTablesTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] a){
  var source=URI.create("https://artemig.mg.gov.br/wp-content/uploads/2026/ato.pdf");
  String text="DELIBERAÇÃO ARTEMIG Nº 123. Free Flow. Vigência a partir de 01/11/2026.\n"+
   "Concessionária: Operadora Exemplo\nRodovia | km | Pórtico | Entrada | Saída | Sentido | Tarifa integral automóvel\n"+
   "MG-459 | 12+750 | P1 | A | B | Norte | R$ 0,60";
  var refs=StateFreeFlowTables.parse(StateTariffReader.State.MG,source,text);
  check(refs.size()==1&&refs.get(0).scope().rule()==TariffReconciliation.Rule.SECTION&&refs.get(0).full().equals(new BigDecimal("0.60")));
  check(StateFreeFlowTables.parse(StateTariffReader.State.MG,source,text.replace("R$ 0,60","R$ 0,60 AVI")).isEmpty());
  check(StateFreeFlowTables.parse(StateTariffReader.State.MG,source,text+" suspensão dos efeitos").isEmpty());
  check(StateFreeFlowTables.parse(StateTariffReader.State.MG,URI.create("https://example.com/ato.pdf"),text).isEmpty());
  System.out.println("Referências Free Flow estaduais aprovadas");
 }
}
