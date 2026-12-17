import br.com.pontopedagio.core.*;
import java.nio.file.*;

/** Apply the bundled geographic evidence without modifying tariff provenance. */
public final class ApplyArtespLocations {
 public static void main(String[] args)throws Exception{
  if(args.length!=3)throw new IllegalArgumentException("catalogo evidencia saida");
  var catalog=NationalTollCatalog.decode(Files.readString(Path.of(args[0])));
  var evidence=OfficialArtespLocations.parse(Files.readString(Path.of(args[1])));
  var result=evidence.apply(catalog);
  Files.writeString(Path.of(args[2]),NationalTollCatalog.encode(result.catalog()));
  System.out.println("Atualizadas="+result.updated()+" conflitos="+result.conflicts());
 }
}
