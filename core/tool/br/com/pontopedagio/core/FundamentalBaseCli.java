package br.com.pontopedagio.core;

import java.nio.file.*;
import java.time.*;
import java.util.*;

/** Reproducible offline audit of the same catalog used by the app. */
public final class FundamentalBaseCli {
 private static String cell(Object value){return String.valueOf(value).replace('\t',' ').replace('\n',' ').replace('\r',' ');}
 public static void main(String[] args)throws Exception{
  if(args.length!=3)throw new IllegalArgumentException("assets data pasta");
  Path assets=Path.of(args[0]),output=Path.of(args[2]);LocalDate day=LocalDate.parse(args[1]);
  var artesp=OfficialArtespLocations.parse(Files.readString(assets.resolve("artesp-locais-v1.tsv")));
  var proofs=FundamentalProofLedger.parse(Files.readString(assets.resolve("fundamental-proofs-v1.tsv")));
  var catalog=BundledCatalog.apply(NationalTollCatalog.decode(Files.readString(assets.resolve("national-toll-catalog-v1.snapshot"))),
   artesp,Files.readString(assets.resolve("nova381-pedagios-2026-12-17.json")));
  var report=FundamentalBase.inspect(catalog,day,artesp,proofs);
  Files.createDirectories(output);
  var rows=new ArrayList<>(report.rows());
  var tolls=new HashMap<String,NationalTollCatalog.Toll>();for(var t:catalog.tolls())tolls.putIfAbsent(t.id(),t);
  rows.sort(Comparator.<FundamentalBase.Row,CoveragePriority.Rank>comparing(r->CoveragePriority.rank(tolls.get(r.id())))
   .thenComparing(FundamentalBase.Row::uf).thenComparing(FundamentalBase.Row::road).thenComparingInt(FundamentalBase.Row::km));
  var detail=new StringBuilder("uf\trodovia\tkm_metros\tid\tregra\tdimensao\testado\tresponsavel\tfingerprint\tdetalhe\tfontes\n");
  for(var row:rows)for(var d:FundamentalBase.Dimension.values()){
   var f=row.facts().get(d);
   detail.append(String.join("\t",List.of(row.uf(),cell(row.road()),""+row.km(),cell(row.id()),row.rule().name(),
    d.name(),f.state().name(),FundamentalBase.owner(d).name(),FundamentalProofLedger.fingerprint(tolls.get(row.id()),day),cell(f.detail()),cell(String.join(" | ",f.sources()))))).append('\n');
  }
  Files.writeString(output.resolve("registros.tsv"),detail);
  var plan=new StringBuilder("uf\trodovia\tkm_metros\tid\tdimensao\tresponsavel\testado\n");
  for(var row:rows)for(var d:row.gaps())plan.append(String.join("\t",List.of(row.uf(),cell(row.road()),""+row.km(),
   cell(row.id()),d.name(),FundamentalBase.owner(d).name(),row.facts().get(d).state().name()))).append('\n');
  Files.writeString(output.resolve("plano.tsv"),plan);
  String summary=FundamentalBase.summary(report)+"\n\nRegistros com todas as dimensões comprovadas\n"+
   String.join("\n",CoveragePriority.PRIMARY.stream().map(uf->uf+" · "+report.complete(uf)+"/"+report.total(uf)).toList())+"\n";
  Files.writeString(output.resolve("resumo.txt"),summary);System.out.print(summary);
 }
}
