package br.com.pontopedagio.core;
import java.math.BigDecimal;
import java.net.URI;
import java.time.*;
import java.util.*;

public final class StateStructuredTariffsTest {
 static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
 static void test(StateTariffReader.State state,String agency,String road,URI source){
  var t=new NationalTollCatalog.Toll("id","Praça Central","Operadora Exemplo",road,state.name(),"Cidade",123500,
   "-22.12345","-45.12345",agency,"ambos","Praça física","Ativa",Map.of("categoria_1",new BigDecimal("8.00")),
   LocalDate.of(2026,11,1),null,NationalTollCatalog.SourceKind.OFFICIAL_OPERATOR,
   "https://www.gov.br/antt/operadora",Instant.now());
  var cat=new NationalTollCatalog.Catalog(List.of(t),Instant.now(),0,Set.of(state.name()));
  String body="DELIBERAÇÃO "+agency+" Operadora Exemplo. Vigência a partir de 01/11/2026.\n"+
   "Rodovia | km | Praça | Tarifa integral automóvel\n"+road+" | 123+500 | Praça Central | R$ 8,50";
  byte[] bytes={1,2,3};
  var rows=StateStructuredTariffs.parse(state,source,bytes,body,Instant.now(),cat);
  check(rows.size()==1&&rows.get(0).price().equals(new BigDecimal("8.50")),"ato substitui aviso de mesma vigência");
  check(StateStructuredTariffs.parse(state,source,bytes,body.replace("123+500","123+501"),Instant.now(),cat).isEmpty(),"km diferente");
  check(StateStructuredTariffs.parse(state,source,bytes,body.replace("Tarifa integral automóvel","Tarifa AVI"),Instant.now(),cat).isEmpty(),"TAG não é integral");
  check(StateStructuredTariffs.parse(state,source,bytes,body+" suspensão dos efeitos",Instant.now(),cat).isEmpty(),"suspensão");
  check(StateStructuredTariffs.parse(state,source,bytes,body.replace("01/11/2026","01/11/2025"),Instant.now(),cat).isEmpty(),"ato anterior");
 }
 public static void main(String[] args){
  test(StateTariffReader.State.MG,"ARTEMIG","MG-459",URI.create("https://artemig.mg.gov.br/wp-content/uploads/2026/ato.pdf"));
  test(StateTariffReader.State.RJ,"AGETRANSP","RJ-124",URI.create("https://www.agetransp.rj.gov.br/atos-normativos/deliberacoes/numero/123/download"));
  System.out.println("Leitura estadual por identidade e vigência aprovada");
 }
}
