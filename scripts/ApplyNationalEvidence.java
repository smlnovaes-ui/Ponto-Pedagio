import br.com.pontopedagio.core.*;
import java.nio.file.*;

/** Rebuild the bundled catalog from reviewed source snapshots. */
public final class ApplyNationalEvidence {
 public static void main(String[] args)throws Exception{
  if(args.length!=4)throw new IllegalArgumentException("catalogo artesp_tsv nova381_json saida");
  var catalog=NationalTollCatalog.decode(Files.readString(Path.of(args[0])));
  var artesp=OfficialArtespLocations.parse(Files.readString(Path.of(args[1]))).apply(catalog);
  var nova=OfficialNova381Catalog.apply(OfficialRotaBandeirasCatalog.apply(OfficialRioSantosFreeFlow.apply(OfficialReviewedTariffs.apply(artesp.catalog()),OfficialRioSantosFreeFlow.OBSERVED)),Files.readString(Path.of(args[2])),OfficialNova381Catalog.SNAPSHOT_AT);
  Files.writeString(Path.of(args[3]),NationalTollCatalog.encode(nova));
  System.out.println("ARTESP atualizadas="+artesp.updated()+" conflitos="+artesp.conflicts()+
   " Nova381 conciliadas="+nova.tolls().stream().filter(OfficialNova381Catalog::hasRule).count());
 }
}
