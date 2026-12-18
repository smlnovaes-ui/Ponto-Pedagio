package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

/**
 * Offline lessons distilled from ChatGPT-assisted research on 18 December 2026.
 * Sources, rather than model output, establish tariffs. These lessons never
 * certify a crossing or silently resolve conflicting publications.
 */
public final class ChatGptTollLessons {
 private ChatGptTollLessons(){}
 public static final String CNL_OPERATOR="https://novolitoral.com.br/imprensa/tarifas-da-cobranca-eletronica-da-cnl-serao-atualizadas-pelo-ipca-partir-de-1o-de-novembro/";
 public static final String CNL_LOCATIONS="https://novolitoral.com.br/pedagio-eletronico/";
 public static final String CNL_REGULATOR="https://www.artesp.sp.gov.br/artesp/%21ut/p/z0/04_Sj9CPykssy0xPLMnMz0vMAfIjo8ziDSzMTIyM3Q2MLUP9XAzMfCwD3E08fb2MLAz0g1Pz9AuyHRUBsXbpBA%21%21/?1dmy=&pswid=Z7_086423G03P6OD063UB6S239RS4&urile=wcm%3Apath%3A%2Fwcm%2Fconnect%2Fartesp_content%2Fartesp%2Fnoticias%2Ftarifas+da+cobranca+eletronica+da+cnl+novembro";
 public static final String MINAS_OPERATOR="https://eprsuldeminas.com.br/tarifa-de-pedagio-no-sul-de-minas-sera-reajustada-a-partir-de-16-de-novembro/";
 public static final Instant OBSERVED=Instant.parse("2026-12-18T16:00:00Z");
 public enum Check { ROAD_AND_KM, DIRECTION, ACTUAL_PASSAGE, VEHICLE_CATEGORY, EFFECTIVE_DATE,
  FULL_TARIFF, ENTRY_EXIT_SCOPE, TIME_WINDOW, REGULATORY_STATUS, SOURCE_CONFLICT }
 public record Lesson(String owner,String reviewer,Set<Check> checks,List<String> sources){
  public Lesson{checks=Set.copyOf(checks);sources=List.copyOf(sources);}
 }
 public static final List<Lesson> LESSONS=List.of(
  new Lesson("CARTOGRAFO","ARGOS",Set.of(Check.ROAD_AND_KM,Check.DIRECTION,Check.ACTUAL_PASSAGE),List.of(CNL_LOCATIONS)),
  new Lesson("PESQUISADOR","ARGOS",Set.of(Check.VEHICLE_CATEGORY,Check.EFFECTIVE_DATE,Check.FULL_TARIFF,Check.REGULATORY_STATUS,Check.SOURCE_CONFLICT),
   List.of(CNL_OPERATOR,CNL_REGULATOR,MINAS_OPERATOR,StateTariffControls.MG_NOTICE.toString())),
  new Lesson("PASCAL","ARGOS",Set.of(Check.ENTRY_EXIT_SCOPE,Check.TIME_WINDOW,Check.ACTUAL_PASSAGE),List.of(OfficialDutraFreeFlow.SOURCE,OfficialRioSantosFreeFlow.RULE_SOURCE))
 );
 public static String guidance(String owner){
  return switch(owner){
   case "CARTOGRAFO" -> "Confirmar rodovia, km, sentido e passagem efetiva. Pórtico de monitoramento não cobra.";
   case "PESQUISADOR" -> "Conferir categoria, tarifa integral, vigência, suspensão e divergências entre fontes.";
   case "PASCAL" -> "Aplicar a regra comprovada de horário ou entrada e saída. Manter pendências sem evidência.";
   case "ARGOS" -> "Revisar as evidências e impedir o fechamento quando houver conflito.";
   default -> "";
  };
 }
 public record Conflict(BigDecimal regulator,BigDecimal operator,String scope,List<String> sources){
  public Conflict{sources=List.copyOf(sources);}
 }
 public static Optional<Conflict> conflict(NationalTollCatalog.Toll t){
  // Only the specifically published Mogi / Estrada da Pedreira partial trip.
  if(t.uf().equals("SP")&&t.road().equals("SP-088")&&Set.of(41600,40800).contains(t.kmMeters())&&
     Set.of("concessionaria_novo_litoral","novo_litoral","cnl","consorcio_novo_litoral").contains(NationalPlazaCatalog.norm(t.concession())))
   return Optional.of(new Conflict(new BigDecimal("0.62"),new BigDecimal("0.60"),
    "Mogi / acesso Estrada da Pedreira km 43+100 a Arujá",List.of(CNL_REGULATOR,CNL_OPERATOR)));
  return Optional.empty();
 }
 /** A known conflicting partial rate cannot be treated as a fixed passage. */
 public static boolean blocksFixedCharge(NationalTollCatalog.Toll t){return conflict(t).isPresent();}
}
