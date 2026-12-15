package br.com.pontopedagio.core;
import java.time.*;
import java.util.*;

public final class MoreiraReconciliationTest {
 private static final LocalDate D=MoreiraRoundTrip.DAY;
 private static final LocalDateTime A=D.atTime(8,55), B=D.atTime(11,40);
 private static void check(boolean pass){if(!pass)throw new AssertionError();}
 private static void rejects(Runnable action){try{action.run();throw new AssertionError("Reconciliação indevida");}catch(IllegalArgumentException expected){}}
 private static StatementReview.Candidate pick(Extractor.Transaction t){return new StatementReview.Candidate(t,new Association.Decision(Association.Status.DUVIDOSA,"aguarda geometria"));}
 private static ReportDocument.Passage row(String id,LocalDateTime t){return new ReportDocument.Passage(
  new ReportGate.Row(id,new Association.Decision(Association.Status.COMPATIVEL,"geometria de teste"),true,ReportGate.Provenance.RECONSTRUCTED,1710L),
  t,"BR-116","86,900","Moreira César","fixture",D,D.plusDays(1));}
 private static List<ReportDocument.Passage> reconcile(String mode,Extractor.Statement doc,List<StatementReview.Candidate> picked){
  return MoreiraRoundTrip.reconcile(mode,"ABC1D23",picked,doc,List.of(row("recon-CRESCENTE",A),row("recon-DECRESCENTE",B)),List.of(A,B));
 }
 public static void main(String... x){
  String first="03/12/2026 08:56 CARRO ABC1D23 PEDAGIO MOREIRA CÉSAR SUL 16,25";
  String back="03/12/2026 11:39 CARRO ABC1D23 PEDAGIO MOREIRA CÉSAR NORTE 16,25";
  var partial=ImportReview.parse(first);
  var full=ImportReview.parse(first+"\n"+back);
  var none=ImportReview.parse("");
  check(partial.transactions().size()==1&&partial.unresolvedLines().isEmpty());
  check(full.transactions().size()==2&&full.unresolvedLines().isEmpty());
  var paid=partial.transactions().get(0);
  var result=reconcile("Parcial",partial,List.of(pick(paid)));
  check(result.size()==2&&result.get(0).time().equals(paid.time())&&result.get(0).gate().id().equals(paid.id()));
  check(result.get(0).gate().officialCents()==1710&&paid.debitCents()==1625);
  check(result.get(1).gate().provenance()==ReportGate.Provenance.RECONSTRUCTED);
  var reverse=ImportReview.parse(back);
  result=reconcile("Parcial",reverse,List.of(pick(reverse.transactions().get(0))));
  check(result.get(0).gate().provenance()==ReportGate.Provenance.RECONSTRUCTED&&result.get(1).gate().provenance()!=ReportGate.Provenance.RECONSTRUCTED);
  check(reconcile("Completo",full,full.transactions().stream().map(MoreiraReconciliationTest::pick).toList()).stream().noneMatch(p->p.gate().provenance()==ReportGate.Provenance.RECONSTRUCTED));
  check(reconcile("Não tenho",none,List.of()).stream().allMatch(p->p.gate().provenance()==ReportGate.Provenance.RECONSTRUCTED));
  rejects(()->reconcile("Parcial",full,List.of(pick(full.transactions().get(0)))));
  rejects(()->reconcile("Completo",partial,List.of(pick(paid))));
  for(String invalid:List.of(first.replace("SUL","NORTE"),first.replace("ABC1D23","ABC9D23"),first.replace("08:56","10:00"),first.replace("MOREIRA CÉSAR","OUTRA PRAÇA"))){
   var doc=ImportReview.parse(invalid);rejects(()->reconcile("Parcial",doc,List.of(pick(doc.transactions().get(0)))));
  }
  System.out.println("Reconciliação Moreira: 3 modos, 2 sentidos e rejeição de extrato omitido/ambíguo aprovados.");
 }
}
