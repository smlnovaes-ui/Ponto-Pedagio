package br.com.pontopedagio.core;
import java.util.*;

/** Association suggestions preserve every imported transaction. No automatic selection. */
public final class StatementReview {
 private StatementReview(){}
 public record Candidate(Extractor.Transaction transaction, Association.Decision decision){}
 public record Review(List<Candidate> candidates,List<Integer> unresolvedLines){
  public Review{candidates=List.copyOf(candidates);unresolvedLines=List.copyOf(unresolvedLines);}
  public List<Candidate> confirm(Set<String> ids){
   Objects.requireNonNull(ids);var selected=new ArrayList<Candidate>();
   for(var c:candidates)if(ids.contains(c.transaction.id())){
    if(c.decision.status()==Association.Status.INCOMPATIVEL||c.transaction.kind()!=Extractor.Kind.PASSAGE||c.transaction.debitCents()<0)throw new IllegalStateException("Registro não elegível");
    selected.add(c);
   }
   if(selected.size()!=ids.size())throw new IllegalArgumentException("IDs desconhecidos ou duplicados");
   return List.copyOf(selected);
  }
 }
 public record Geography(String plazaId,String direction){}
 public static Review evaluate(Extractor.Statement statement,Association.Appointment appointment,Map<String,Geography> geography,Map<String,String> assignments){
  var items=new ArrayList<Candidate>();var seen=new HashSet<String>();
  for(var t:statement.transactions()){
   if(!seen.add(t.id()))throw new IllegalArgumentException("ID duplicado na importação");
   Association.Decision decision;
   if(t.kind()==Extractor.Kind.NON_TOLL||t.debitCents()<0)decision=new Association.Decision(Association.Status.INCOMPATIVEL,"Lançamento não elegível");
   else {
    var g=geography.get(t.id());
    decision=Association.evaluate(new Association.Passage(t.id(),t.plate(),t.time(),g==null?null:g.plazaId(),g==null?null:g.direction(),t.debitCents()),appointment,assignments);
    if(t.kind()==Extractor.Kind.UNKNOWN&&decision.status()!=Association.Status.INCOMPATIVEL)decision=new Association.Decision(Association.Status.DUVIDOSA,"Tipo de lançamento não confirmado");
   }
   items.add(new Candidate(t,decision));
  }
  return new Review(items,statement.unresolvedLines());
 }
}
