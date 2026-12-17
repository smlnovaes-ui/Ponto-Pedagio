package br.com.pontopedagio.core;
import java.nio.file.*;
import java.time.*;
public final class LocalRouteSmoke {
 public static void main(String[] args)throws Exception{
  Path assets=Path.of(args[0]);
  var catalog=BundledCatalog.apply(NationalTollCatalog.decode(Files.readString(assets.resolve("national-toll-catalog-v1.snapshot"))),
   OfficialArtespLocations.parse(Files.readString(assets.resolve("artesp-locais-v1.tsv"))),
   Files.readString(assets.resolve("nova381-pedagios-2026-12-17.json")));
  for(String destination: new String[]{"Santos/SP","Belo Horizonte/MG","São Paulo/SP","Poços de Caldas/MG","Juiz de Fora/MG","Vitória/ES"}){
   var trip=LocalRouteCache.roundTrip("Lorena/SP",destination,p->Files.readString(assets.resolve(p))).orElseThrow(
    ()->new IllegalStateException("Rota ausente ou inválida: "+destination));
   var a=trip.outbound().alternatives().get(0);var b=trip.inbound().alternatives().get(0);
   var sa=TollRouteSimulator.simulate(a,catalog,LocalDate.of(2026,12,17));
   var sb=TollRouteSimulator.simulate(b,catalog,LocalDate.of(2026,12,17));
   System.out.printf(java.util.Locale.ROOT,"Lorena ↔ %s | %.1f / %.1f km | rodovias %d/%d | físicas %d/%d | FF %d/%d | subtotal R$ %s/%s%n",
    destination,a.distanceMeters()/1000,b.distanceMeters()/1000,a.roads().size(),b.roads().size(),
    sa.physical().size(),sb.physical().size(),sa.freeFlow().size(),sb.freeFlow().size(),sa.confirmedTotal(),sb.confirmedTotal());
   if(a.roads().isEmpty()||b.roads().isEmpty())throw new AssertionError("Rodovias ausentes");
  }
 }
}
