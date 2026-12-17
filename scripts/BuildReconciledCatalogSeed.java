import br.com.pontopedagio.core.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.util.*;

/** Build a zero-blocker APK seed while preserving the separately audited regional rows. */
public final class BuildReconciledCatalogSeed {
 public static void main(String[] args)throws Exception{
  if(args.length!=3)throw new IllegalArgumentException("full.snapshot curated.snapshot output.snapshot");
  var full=NationalTollCatalog.decode(new String(Files.readAllBytes(Paths.get(args[0])),StandardCharsets.UTF_8));
  var curated=NationalTollCatalog.decode(new String(Files.readAllBytes(Paths.get(args[1])),StandardCharsets.UTF_8));
  if(full.tolls().size()<400)throw new IllegalArgumentException("snapshot nacional truncado: "+full.tolls().size()+" registros");
  var base=NationalCatalogReconciler.reconcile(full,full.retrievedAt()).catalog();
  var rows=new LinkedHashMap<String,NationalTollCatalog.Toll>();
  base.tolls().forEach(t->rows.put(NationalTollCatalog.identity(t),t));
  for(var audited:curated.tolls())if(audited.carTariff()!=null){
   if(audited.id().equals("anttp6"))rows.entrySet().removeIf(entry->{
    var toll=entry.getValue();return toll.uf().equals("SP")&&toll.road().equals("BR-116")&&
     Math.abs(toll.kmMeters()-86_900)<=1_000&&normalize(toll.name()).contains("moreira_cesar");
   });
   rows.put(NationalTollCatalog.identity(audited),audited);
  }
  var ufs=new LinkedHashSet<String>();rows.values().forEach(t->ufs.add(t.uf()));
  var combined=new NationalTollCatalog.Catalog(new ArrayList<>(rows.values()),full.retrievedAt(),0,ufs);
  var finalCatalog=NationalCatalogReconciler.reconcile(combined,full.retrievedAt()).catalog();
  var auditDay=full.retrievedAt().atZone(ZoneId.of("America/Sao_Paulo")).toLocalDate();
  var quality=NationalCatalogQuality.inspect(finalCatalog,auditDay);
  var radius=NationalCatalogQuality.radiusStatus(finalCatalog,auditDay,-22.7338,-45.1243,1_000);
  if(quality.blockers()!=0||quality.duplicateCandidates()!=0||radius.blockersWithinRadius()!=0)
   throw new IllegalStateException("seed rejeitado: "+quality.summary()+"; bloqueios no raio="+radius.blockersWithinRadius());
  Files.write(Paths.get(args[2]),NationalTollCatalog.encode(finalCatalog).getBytes(StandardCharsets.UTF_8),
   StandardOpenOption.CREATE,StandardOpenOption.TRUNCATE_EXISTING);
  System.out.println("seed="+finalCatalog.tolls().size()+"; "+quality.summary()+"; raio="+radius.blockersWithinRadius());
 }
 private static String normalize(String value){
  return java.text.Normalizer.normalize(value,java.text.Normalizer.Form.NFD).replaceAll("\\p{M}","").toLowerCase(Locale.ROOT)
   .replaceAll("[^a-z0-9]+","_").replaceAll("^_|_$","");
 }
}
