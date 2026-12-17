package br.com.pontopedagio.core;

import java.time.LocalDate;
import java.math.BigDecimal;

/** Explicit per-passage rules. Other Free Flow records may use entry/exit matrices. */
public final class FixedFreeFlowRules {
 private FixedFreeFlowRules(){}
 public static boolean hasFixedRule(NationalTollCatalog.Toll t){
  return OfficialRioSantosFreeFlow.hasRule(t)||OfficialNova381Catalog.hasRule(t)||(t.id().startsWith("ecovias-siga-facil-2026-")&&((t.road().equals("SP-150")&&t.kmMeters()==33000)||
   (t.road().equals("SP-160")&&(t.kmMeters()==29300||t.kmMeters()==37300)))&&t.uf().equals("SP")&&t.sourceUrl().equals(OfficialAnchietaImigrantesCatalog.SOURCE)&&TollSemantics.active(t));
 }
 public static BigDecimal charge(OpenRouting.Geometry geometry,TollRouteSimulator.Passage passage,LocalDate day){
  var t=passage.toll();
  // Only explicitly documented per-passage rules are eligible.
  if(!hasFixedRule(t)||!TollRouteSimulator.hasLocalRoadEvidence(geometry,passage))return null;
  return OfficialRioSantosFreeFlow.hasRule(t)?OfficialRioSantosFreeFlow.rate(t,day):t.verifiedTariff(1,day);
 }
 public static BigDecimal chargeAt(OpenRouting.Geometry geometry,TollRouteSimulator.Passage passage,java.time.LocalDateTime local){
  var t=passage.toll();
  if(local==null||!hasFixedRule(t)||!TollRouteSimulator.hasLocalRoadEvidence(geometry,passage))return null;
  return OfficialRioSantosFreeFlow.hasRule(t)?OfficialRioSantosFreeFlow.rate(t,local):t.verifiedTariff(1,local.toLocalDate());
 }
}
