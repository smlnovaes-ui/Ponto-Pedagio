package br.com.pontopedagio.core;

import java.util.*;
import static br.com.pontopedagio.core.Association.*;

/** Binds an approved report to its immutable evidence and NEXUS revision.
 * The caller supplies verified tariff values and confirmed associations.
 * No external evidence is fetched here. */
public final class ReportGate {
 private ReportGate(){}
 public enum Provenance { EXTRACT, RECONSTRUCTED, EXTRACT_WITH_INFERRED_GEOGRAPHY }
 public record Row(String id, Decision decision, boolean confirmed, Provenance provenance, Long officialCents){
  public Row { Objects.requireNonNull(id);Objects.requireNonNull(decision);Objects.requireNonNull(provenance);if(id.isBlank())throw new IllegalArgumentException("ID vazio"); }
 }
 public record Preview(long revision, List<Row> rows, long totalCents){
  public Preview {rows=List.copyOf(rows);}
 }
 private static long validate(List<Row> rows){
  Map<String,Long> tariff=new HashMap<>();Set<String> ids=new HashSet<>();
  for(Row row:rows){
   if(!ids.add(row.id()))throw new IllegalStateException("Duplicidade");
   if(row.decision().status()==Status.INCOMPATIVEL || !row.confirmed())throw new IllegalStateException("Associação não confirmada/incompatível");
   if(row.officialCents()==null || row.officialCents()<0)throw new IllegalStateException("Tarifa pendente");
   tariff.put(row.id(),row.officialCents());
  }
  return totalOfficial(tariff,ids);
 }
 public static Preview prepare(Nexus.Session session,List<Row> rows){
  if(Nexus.next(session).status()!=Nexus.Status.PREVIEW)throw new IllegalStateException("Fluxo não pronto");
  List<Row> copy=List.copyOf(rows);return new Preview(session.revision(),copy,validate(copy));
 }
 public static final class Approval {
  private final Nexus.Session session; private final Preview preview;
  private Approval(Nexus.Session session,Preview preview){this.session=session;this.preview=preview;}
  public boolean canIssue(Nexus.Session current,List<Row> rows){
   return current==session && current.canIssue() && current.revision()==preview.revision() && preview.rows().equals(rows);
  }
  public Preview preview(){return preview;}
 }
 public static Approval approve(Nexus.Session session,Preview preview,List<Row> currentRows){
  if(preview.revision()!=session.revision() || !preview.rows().equals(currentRows) || validate(currentRows)!=preview.totalCents() || !session.approve(preview.revision()))throw new IllegalStateException("Prévia desatualizada ou inválida");
  return new Approval(session,preview);
 }
}
