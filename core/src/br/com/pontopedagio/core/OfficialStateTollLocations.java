package br.com.pontopedagio.core;

import java.time.*;
import java.util.*;

/** Via Lagos location from AGETRANSP, with an approximate map reference. */
public final class OfficialStateTollLocations {
 private OfficialStateTollLocations(){}
 public static final String VIA_LAGOS_LOCATION="https://www2.agetransp.rj.gov.br/arquivos/ouvidoria/carta-servicos-agetransp-2024.pdf#page=23";
 public static final String VIA_LAGOS_MAP="https://brfirmas.org/Ped%C3%A1gio%2BVia%2BLagos-41759";
 public static final String VIA_LAGOS_TARIFF="https://www.agetransp.rj.gov.br/operadoras/vialagos";
 // Reviewed against the regulator's published table on 18 December 2026.
 public static final Instant REVIEWED=Instant.parse("2026-12-18T14:39:09Z");
 private static final LocalDate EFFECTIVE=LocalDate.of(2025,8,1);
 private static final Map<String,java.math.BigDecimal> PRICES=Map.of(
  "categoria_1",new java.math.BigDecimal("18.40"),"via_lagos_feriado",new java.math.BigDecimal("30.60"));
 public static NationalTollCatalog.Catalog apply(NationalTollCatalog.Catalog catalog){
  if(catalog.tolls().isEmpty())return catalog;
  var rows=new ArrayList<NationalTollCatalog.Toll>();boolean found=false;
  for(var t:catalog.tolls()){
   boolean match=t.uf().equals("RJ")&&t.road().equals("RJ-124")&&t.kmMeters()==22000&&
    Set.of("via_lagos","ccr_via_lagos").contains(NationalPlazaCatalog.norm(t.concession()))&&
    TollSemantics.confirmedActive(t)&&TollSemantics.kind(t)==TollSemantics.Kind.PHYSICAL;
   if(match){
    found=true;
    if(t.validFrom()==null||!t.validFrom().isAfter(EFFECTIVE))
     t=new NationalTollCatalog.Toll(t.id(),t.name(),t.concession(),t.road(),t.uf(),t.municipality(),t.kmMeters(),
      t.latitude(),t.longitude(),t.regulator(),t.direction(),t.type(),t.status(),PRICES,EFFECTIVE,null,
      NationalTollCatalog.SourceKind.OFFICIAL_STATE,VIA_LAGOS_TARIFF,REVIEWED);
   }
   rows.add(t);
  }
  if(!found&&!catalog.tolls().stream().anyMatch(t->t.uf().equals("RJ")&&t.road().equals("RJ-124")&&
     Math.abs(t.kmMeters()-22000)<=1000&&NationalPlazaCatalog.norm(t.concession()).contains("via_lagos")))
   rows.add(new NationalTollCatalog.Toll("state-vialagos-rj124-22","Via Lagos","Via Lagos","RJ-124","RJ","Rio Bonito",22000,
    "-22.800937","-42.464355","AGETRANSP","Ambos","Praça física","Ativa",PRICES,EFFECTIVE,null,
    NationalTollCatalog.SourceKind.OFFICIAL_STATE,VIA_LAGOS_TARIFF,REVIEWED));
  return new NationalTollCatalog.Catalog(rows,catalog.retrievedAt(),catalog.rejected(),catalog.coveredUfs());
 }
}
