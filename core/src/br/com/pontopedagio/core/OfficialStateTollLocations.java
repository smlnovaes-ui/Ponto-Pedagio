package br.com.pontopedagio.core;

import java.time.*;
import java.util.*;

/** Via Lagos location from AGETRANSP, with an approximate map reference. */
public final class OfficialStateTollLocations {
 private OfficialStateTollLocations(){}
 public static final String VIA_LAGOS_LOCATION="https://www2.agetransp.rj.gov.br/arquivos/ouvidoria/carta-servicos-agetransp-2024.pdf#page=23";
 public static final String VIA_LAGOS_MAP="https://brfirmas.org/Ped%C3%A1gio%2BVia%2BLagos-41759";
 public static NationalTollCatalog.Catalog apply(NationalTollCatalog.Catalog catalog){
  if(catalog.tolls().isEmpty()||catalog.tolls().stream().anyMatch(t->t.uf().equals("RJ")&&t.road().equals("RJ-124")&&
     Math.abs(t.kmMeters()-22000)<=1000&&NationalPlazaCatalog.norm(t.concession()).contains("via_lagos")))return catalog;
  var rows=new ArrayList<>(catalog.tolls());
  rows.add(new NationalTollCatalog.Toll("state-vialagos-rj124-22","Via Lagos","Via Lagos","RJ-124","RJ","Rio Bonito",22000,
   "-22.800937","-42.464355","AGETRANSP","Ambos","Praça física","Ativa",Map.of(),null,null,
   NationalTollCatalog.SourceKind.OFFICIAL_STATE,VIA_LAGOS_LOCATION,Instant.EPOCH));
  return new NationalTollCatalog.Catalog(rows,catalog.retrievedAt(),catalog.rejected(),catalog.coveredUfs());
 }
}
