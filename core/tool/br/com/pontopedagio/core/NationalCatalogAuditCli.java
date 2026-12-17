package br.com.pontopedagio.core;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.*;

/** Host-side gate for the exact snapshot persisted by the Android workflow. */
public final class NationalCatalogAuditCli {
 private NationalCatalogAuditCli(){}

 public static void main(String[] args)throws Exception{
  if(args.length<7||args.length>9)throw new IllegalArgumentException(
   "uso: snapshot data latitude longitude raio_km relatorio.tsv require_zero(true|false) [reconcile(true|false)] [manifest]");
  Path snapshot=Paths.get(args[0]),reportFile=Paths.get(args[5]);
  LocalDate day=LocalDate.parse(args[1]);
  double latitude=Double.parseDouble(args[2]),longitude=Double.parseDouble(args[3]),radius=Double.parseDouble(args[4]);
  boolean requireZero=Boolean.parseBoolean(args[6]);
  boolean reconcile=args.length>=8&&Boolean.parseBoolean(args[7]);
  String encoded=new String(Files.readAllBytes(snapshot),StandardCharsets.UTF_8);
  NationalTollCatalog.Catalog catalog=NationalTollCatalog.decode(encoded);
  if(args.length==9){
   Path manifestPath=Paths.get(args[8]);
   NationalCatalogManifest.Snapshot manifest=NationalCatalogManifest.decode(
    new String(Files.readAllBytes(manifestPath),StandardCharsets.UTF_8));
   if(!NationalCatalogManifest.matches(manifest,catalog))throw new IllegalArgumentException("manifesto não corresponde ao snapshot auditado");
   System.out.println("manifest_matches=true");
  }
  NationalCatalogReconciler.Result reconciliation=null;
  if(reconcile){reconciliation=NationalCatalogReconciler.reconcile(catalog,java.time.Instant.now());catalog=reconciliation.catalog();}
  NationalCatalogQuality.Report quality=NationalCatalogQuality.inspect(catalog,day);
  NationalCatalogQuality.RadiusStatus priority=NationalCatalogQuality.radiusStatus(catalog,day,latitude,longitude,radius);

  List<String> lines=new ArrayList<>();
  lines.add("severity\tkind\ttoll_id\tdetail");
  for(var issue:quality.issues())if(issue.severity()==NationalCatalogQuality.Severity.BLOCKER)
   lines.add(tsv(issue.severity().name())+'\t'+tsv(issue.kind().name())+'\t'+tsv(issue.tollId())+'\t'+tsv(issue.detail()));
  Files.write(reportFile,lines,StandardCharsets.UTF_8,StandardOpenOption.CREATE,StandardOpenOption.TRUNCATE_EXISTING);

  System.out.println("records="+quality.records());
  System.out.println("physical="+quality.physical());
  System.out.println("free_flow="+quality.freeFlow());
  System.out.println("non_charge="+quality.nonCharge());
  System.out.println("car_tariffs="+quality.carTariffs());
  System.out.println("car_exemptions="+quality.carExemptions());
  System.out.println("blockers="+quality.blockers());
  System.out.println("duplicate_candidates="+quality.duplicateCandidates());
  for(var issue:quality.issues())if(issue.kind()==NationalCatalogQuality.IssueKind.DUPLICATE_CANDIDATE)
   System.out.println("duplicate_detail="+tsv(issue.detail()));
  System.out.println("blockers_within_radius="+priority.blockersWithinRadius());
  System.out.println("blockers_outside_radius="+priority.blockersOutsideRadius());
  System.out.println("blockers_without_coordinates="+priority.blockersWithoutCoordinates());
  System.out.println("blocker_report="+reportFile);
  if(reconciliation!=null)System.out.println("reconciliation="+reconciliation.summary());
  if(requireZero&&(quality.blockers()!=0||priority.blockersWithinRadius()!=0))System.exit(2);
 }

 private static String tsv(String value){return (value==null?"":value).replace('\t',' ').replace('\r',' ').replace('\n',' ');}
}
