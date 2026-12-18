package br.com.pontopedagio.core;

import java.nio.file.*;
import java.time.LocalDate;
import java.util.*;

/** Export all records and all gaps, including unknown radius and Free Flow rules. */
public final class NationalCoverageAuditCli {
 public static void main(String[] args)throws Exception{
  if(args.length!=3)throw new IllegalArgumentException("catalogo data pasta_saida");
  var catalog=NationalTollCatalog.decode(Files.readString(Path.of(args[0])));
  var assets=Path.of(args[0]).toAbsolutePath().getParent();
  catalog=BundledCatalog.apply(catalog,OfficialArtespLocations.parse(Files.readString(assets.resolve("artesp-locais-v1.tsv"))),
   Files.readString(assets.resolve("nova381-pedagios-2026-12-17.json")));
  var report=NationalCoverageAudit.inspect(catalog,LocalDate.parse(args[1]));
  var dir=Path.of(args[2]);Files.createDirectories(dir);
  var out=new StringBuilder("prioridade\tuf\trodovia\tkm\tid\tpraca\tconcessao\ttipo\tsituacao\tlocalizacao\tdistancia_lorena_km\tlacunas\tfonte_tarifa_tipo\tfonte_tarifa\n");
  var rows=new ArrayList<>(report.rows());
  rows.sort(Comparator.<NationalCoverageAudit.Row, CoveragePriority.Rank>comparing(r->CoveragePriority.rank(r.toll())).thenComparingInt(r->switch(r.radius()){case "DENTRO"->0;case "INDETERMINADO"->1;default->2;})
   .thenComparing(r->r.toll().uf()).thenComparing(r->r.toll().road()).thenComparingInt(r->r.toll().kmMeters()).thenComparing(r->r.toll().id()));
  for(var r:rows){
   var t=r.toll();
   out.append(String.join("\t",List.of(r.radius(),t.uf(),t.road(),Integer.toString(t.kmMeters()),t.id(),t.name(),t.concession(),
    t.type(),t.status(),r.location(),r.distanceKm()==null?"":String.format(Locale.ROOT,"%.2f",r.distanceKm()),
    String.join(",",r.gaps()),t.sourceKind().name(),t.sourceUrl())).replace('\n',' ').replace('\r',' ')).append('\n');
  }
  Files.writeString(dir.resolve("catalogo-nacional-lacunas.tsv"),out);
  var summary=new StringBuilder("uf\tregistros\tativos_com_lacunas\tdentro_1000km\traio_indeterminado\n");
  var ufs=new LinkedHashSet<String>(CoveragePriority.PRIMARY);
  rows.stream().map(r->r.toll().uf()).sorted().forEach(ufs::add);
  for(var uf:ufs){
   var group=rows.stream().filter(r->r.toll().uf().equals(uf)).toList();
   summary.append(uf).append('\t').append(group.size()).append('\t')
    .append(group.stream().filter(r->!r.gaps().isEmpty()).count()).append('\t')
    .append(group.stream().filter(r->r.radius().equals("DENTRO")&&!r.gaps().isEmpty()).count()).append('\t')
    .append(group.stream().filter(r->r.radius().equals("INDETERMINADO")&&!r.gaps().isEmpty()).count()).append('\n');
  }
  Files.writeString(dir.resolve("catalogo-nacional-por-uf.tsv"),summary);
  report.primaryStates().forEach(s->System.out.println(s));
  System.out.println("registros="+rows.size()+" ativos_com_lacunas="+report.activeWithGaps()+
   " com_lacunas_dentro_1000km="+report.gapInRadius()+" com_lacunas_raio_indeterminado="+report.gapUnknownRadius());
  rows.stream().flatMap(r->r.gaps().stream()).distinct().sorted().forEach(g->System.out.println(g+"="+report.withGap(g)));
 }
}
