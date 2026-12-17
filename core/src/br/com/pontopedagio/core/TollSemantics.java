package br.com.pontopedagio.core;

import java.util.Locale;

/**
 * Regras operacionais compartilhadas pelos importadores, auditoria e simulador.
 *
 * <p>O inventário nacional mistura praças, pórticos, relações tarifárias e
 * validadores técnicos. Esta classe impede que um nome explicitamente Free
 * Flow volte a ser tratado como praça física só porque uma fonte omitiu o
 * campo de modalidade.</p>
 */
public final class TollSemantics {
 private TollSemantics(){}

 public static final String CAR_EXEMPTION_MARKER="isencao_categoria_1";
 public static final String TRAIRAO_EXEMPTION_SOURCE_URL="https://viabrasilbr163.com.br/nossos-servicos/tarifas-de-pedagio";

 public enum Kind { PHYSICAL, FREE_FLOW, NON_CHARGE }

 public static Kind kind(NationalTollCatalog.Toll toll){
  return kind(toll.name(),toll.type());
 }

 public static Kind kind(String name,String type){
  String value=NationalPlazaCatalog.norm(clean(type)+" "+clean(name));
  if(value.contains("validador")||NationalPlazaCatalog.norm(clean(type)).contains("ponto_a_ponto_opcional"))return Kind.NON_CHARGE;
  if(value.contains("free_flow")||value.contains("freeflow")||value.contains("fluxo_livre")||
   value.contains("livre_passagem")||value.contains("portico_eletronico"))return Kind.FREE_FLOW;
  return Kind.PHYSICAL;
 }

 public static String normalizedType(String name,String type){
  if(NationalPlazaCatalog.norm(clean(type)).contains("ponto_a_ponto_opcional"))return "Ponto a Ponto opcional — não cumulativo";
  return switch(kind(name,type)){
   case FREE_FLOW -> "Free Flow";
   case NON_CHARGE -> "Validador técnico — não tarifável";
   case PHYSICAL -> "Praça física";
  };
 }

 public static boolean active(NationalTollCatalog.Toll toll){
  String status=NationalPlazaCatalog.norm(toll.status());
  if(status.contains("inativ")||status.contains("desativ")||status.contains("encerr")||
   status.contains("suspens")||status.contains("histor"))return false;
  String concession=NationalPlazaCatalog.norm(toll.concession());
  if(concession.contains("contrato_encerrado")||concession.contains("caducidade_declarada"))return false;
  return !legacyRioSpViuvaGraca(toll);
 }

 /** Explicit active status is required to confirm a charge. */
 public static boolean confirmedActive(NationalTollCatalog.Toll toll){
  return active(toll)&&java.util.Set.of("ativo","ativa","active").contains(NationalPlazaCatalog.norm(toll.status()));
 }

 public static String normalizedStatus(NationalTollCatalog.Toll toll){
  return active(toll)?(clean(toll.status()).isBlank()?"Desconhecida":clean(toll.status())):"Inativa";
 }

 public static boolean carExempt(NationalTollCatalog.Toll toll){
  return toll.tariffs().containsKey(CAR_EXEMPTION_MARKER);
 }

 /** Regra oficial específica: automóveis têm passagem livre na P3 Trairão. */
 public static boolean isTrairaoCarExemption(NationalTollCatalog.Toll toll){
  String name=NationalPlazaCatalog.norm(toll.name());
  String city=NationalPlazaCatalog.norm(toll.municipality());
  String concession=NationalPlazaCatalog.norm(toll.concession());
  return toll.uf().equals("PA")&&toll.road().equals("BR-163")&&Math.abs(toll.kmMeters()-636_015)<=1_000&&
   name.contains("p3")&&name.contains("trairao")&&city.contains("trairao")&&concession.contains("via_brasil");
 }

 private static boolean legacyRioSpViuvaGraca(NationalTollCatalog.Toll toll){
  if(!toll.uf().equals("RJ")||!toll.road().equals("BR-116"))return false;
  String concession=NationalPlazaCatalog.norm(toll.concession()).replace("_","").toLowerCase(Locale.ROOT);
  if(!concession.contains("riosp"))return false;
  String name=NationalPlazaCatalog.norm(toll.name());
  return name.equals("viuva_graca_norte")||name.equals("viuvinha_norte");
 }

 private static String clean(String value){return value==null?"":value.strip();}
}
