package br.com.pontopedagio.core;
import java.util.*;
/** PASCAL + ARGOS: compute only from selected records and independently reviewed evidence. */
public final class StatementAudit {
 private StatementAudit(){}
 public record Geography(Cartografo.Crossing crossing,String proof,boolean reviewed,String scope){public Geography(Cartografo.Crossing crossing,String proof,boolean reviewed){this(crossing,proof,reviewed,"");}public Geography{Objects.requireNonNull(scope);Objects.requireNonNull(crossing);Objects.requireNonNull(proof);}}
 public record Line(Extractor.Transaction transaction,Long officialCents,Long differenceCents,List<Pesquisador.Evidence> evidence,Geography geography){public Line{evidence=List.copyOf(evidence);}}
 public record Result(List<Line> lines,long debitCents,long verifiedSubtotal,Long reimbursementCents,Long differenceCents,List<String> issues,List<ReportGate.Row> reportRows){
  public Result{lines=List.copyOf(lines);issues=List.copyOf(issues);reportRows=List.copyOf(reportRows);}
  public boolean ready(){return reimbursementCents!=null&&issues.isEmpty();}
 }
 public static Result evaluate(List<StatementReview.Candidate> selection,Map<String,Geography> geography,List<Pesquisador.Evidence> evidence,String category,boolean coverageReviewed){
  var issues=new ArrayList<String>();var lines=new ArrayList<Line>();var rows=new ArrayList<ReportGate.Row>();var ids=new HashSet<String>();var fingerprints=new HashSet<String>();
  long debits=0,verified=0;
  if(selection.isEmpty())issues.add("Nenhuma passagem selecionada; ausência de despesa não comprovada.");
  if(!coverageReviewed)issues.add("Cobertura do atendimento ainda não confirmada.");
  var sorted=new ArrayList<>(selection);sorted.sort(Comparator.comparing((StatementReview.Candidate c)->c.transaction().time()).thenComparing(c->c.transaction().id()));
  for(var c:sorted){
   var t=c.transaction();String id=t.id();
   if(!ids.add(id)||!fingerprints.add(AssociationLedger.fingerprint(t))){issues.add(id+": possível duplicidade.");continue;}
   if(c.decision().status()==Association.Status.INCOMPATIVEL||t.kind()==Extractor.Kind.NON_TOLL||t.debitCents()<0){issues.add(id+": lançamento incompatível.");continue;}
   debits=Math.addExact(debits,t.debitCents());var g=geography.get(id);Long official=null;List<Pesquisador.Evidence> sources=List.of();
   if(g==null||!g.reviewed()||g.proof().isBlank())issues.add(id+": identidade geográfica e sentido pendentes.");
   else{
    var d=Pesquisador.validate(g.crossing(),category,t.time().toLocalDate(),evidence,g.scope());sources=d.evidence();
    if(d.status()!=Pesquisador.Status.VALIDATED||d.cents()==null)issues.add(id+": "+d.reason());
    else{official=d.cents();verified=Math.addExact(verified,official);rows.add(new ReportGate.Row(id,c.decision(),true,ReportGate.Provenance.EXTRACT,official));}
   }
   lines.add(new Line(t,official,official==null?null:Math.subtractExact(official,t.debitCents()),sources,g));
  }
  if(!ids.containsAll(geography.keySet()))issues.add("Evidência geográfica de passagem não selecionada.");
  boolean ok=issues.isEmpty()&&rows.size()==selection.size();
  return new Result(lines,debits,verified,ok?verified:null,ok?Math.subtractExact(verified,debits):null,issues,ok?rows:List.of());
 }
}
