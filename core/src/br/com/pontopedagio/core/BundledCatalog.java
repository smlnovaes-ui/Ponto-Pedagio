package br.com.pontopedagio.core;

/** Apply the same bundled evidence to the Android catalog and offline audits. */
public final class BundledCatalog {
 private BundledCatalog(){}
 public static NationalTollCatalog.Catalog apply(NationalTollCatalog.Catalog input,
   OfficialArtespLocations artesp,String nova381){
  var catalog=OfficialMinasTollLocations.apply(VerifiedTollLocations.apply(OfficialAnchietaImigrantesCatalog.apply(input)));
  catalog=OfficialRotaBandeirasCatalog.apply(OfficialRioSantosFreeFlow.apply(OfficialReviewedTariffs.apply(catalog),OfficialRioSantosFreeFlow.OBSERVED));
  catalog=OfficialRioSpLocations.apply(OfficialStateTollLocations.apply(catalog));
  return OfficialCnlFreeFlow.apply(artesp.apply(OfficialNova381Catalog.apply(catalog,nova381,OfficialNova381Catalog.SNAPSHOT_AT)).catalog());
 }
}
