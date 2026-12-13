package br.com.pontopedagio.core;
import java.util.*;
import java.time.LocalDate;
import static br.com.pontopedagio.core.SpecialistKnowledge.Verdict;
/** Traceability checks, not semantic ground truth; no private data is returned. */
public final class QualityEvaluator {
 private QualityEvaluator(){}
 private static boolean span(String[] lines,int first,int last,String raw){
  return first>=1&&last>=first&&last<=lines.length&&String.join("\n",Arrays.copyOfRange(lines,first-1,last)).equals(raw);
 }
 public static Verdict appointment(Extractor.Appointment a){
  String[] lines=a.original().split("\\R",-1);boolean found=false,uncertain=false;
  for(var c:a.fields().values()){
   for(var e:c.evidence())if(!span(lines,e.firstLine(),e.lastLine(),e.original()))return Verdict.REJECTED;
   if(c.status()==Extractor.Status.EXTRACTED){if(c.evidence().isEmpty())return Verdict.REJECTED;found=true;}
   else if(c.status()!=Extractor.Status.MISSING)uncertain=true;
  }
  return found&&!uncertain?Verdict.VERIFIED:Verdict.PENDING;
 }
 public static Verdict statement(Extractor.Statement s){
  String[] lines=s.original().split("\\R",-1);var ids=new HashSet<String>();var used=new HashSet<Integer>();
  for(var t:s.transactions()){
   if(!ids.add(t.id())||!span(lines,t.firstLine(),t.lastLine(),t.raw())||t.time()==null)return Verdict.REJECTED;
   for(int n=t.firstLine();n<=t.lastLine();n++)if(!used.add(n))return Verdict.REJECTED;
  }
  for(int n:s.unresolvedLines())if(n<1||n>lines.length||used.contains(n))return Verdict.REJECTED;
  return !ids.isEmpty()&&s.unresolvedLines().isEmpty()?Verdict.VERIFIED:Verdict.PENDING;
 }
 /** Exact field precision/recall requires independently annotated expected values. */
 public record Accuracy(int correct,int predicted,int expected){
  public OptionalDouble precision(){return predicted==0?OptionalDouble.empty():OptionalDouble.of((double)correct/predicted);}
  public OptionalDouble recall(){return expected==0?OptionalDouble.empty():OptionalDouble.of((double)correct/expected);}
 }
 public static Accuracy accuracy(Extractor.Appointment a,Map<Extractor.Field,String> reference){
  int correct=0,predicted=0;for(var f:Extractor.Field.values()){var v=a.field(f).value();if(v.isPresent()){predicted++;if(v.get().equals(reference.get(f)))correct++;}}
  return new Accuracy(correct,predicted,reference.size());
 }
 public static Verdict geography(List<Extractor.Transaction> input,StatementInvestigation.Result r){
  var tx=new HashMap<String,Extractor.Transaction>();for(var t:input)if(tx.put(t.id(),t)!=null)return Verdict.REJECTED;
  var seen=new HashSet<String>();boolean pending=input.isEmpty();
  for(var m:r.matches()){
   var t=tx.get(m.transactionId());if(t==null||!seen.add(m.transactionId()))return Verdict.REJECTED;
   if(m.status()!=StatementGeography.Status.CANDIDATE||m.candidates().size()!=1){pending=true;continue;}
   var h=StatementGeography.hints(t.description());var p=m.candidates().get(0);
   if((!h.roads().isEmpty()&&!h.roads().contains(p.road()))||(!h.states().isEmpty()&&!h.states().contains(p.uf()))||(!h.meters().isEmpty()&&!h.meters().contains(p.kmMeters())))return Verdict.REJECTED;
   if(h.roads().isEmpty()||h.states().isEmpty()||h.meters().isEmpty())pending=true;
  }
  return !seen.equals(tx.keySet())?Verdict.REJECTED:pending?Verdict.PENDING:Verdict.VERIFIED;
 }
 public static Verdict editor(Intake i,StatementAudit.Result a,ReportDocument.Data d){
  if(OperationalEvaluator.total(a)!=Verdict.VERIFIED)return Verdict.PENDING;
  var h=d.header();if(!h.company().equals(i.value(Nexus.Field.COMPANY))||!h.assistance().equals(i.value(Nexus.Field.ASSISTANCE))||!h.date().equals(LocalDate.parse(i.value(Nexus.Field.DATE)))||!h.origin().equals(i.value(Nexus.Field.ORIGIN))||!h.destination().equals(i.value(Nexus.Field.DESTINATION)))return Verdict.REJECTED;
  var rows=new HashMap<String,ReportDocument.Passage>();for(var r:d.passages())if(rows.put(r.gate().id(),r)!=null)return Verdict.REJECTED;
  if(rows.size()!=a.lines().size())return Verdict.REJECTED;
  for(var l:a.lines()){
   var r=rows.get(l.transaction().id());var p=l.geography().crossing().plaza();
   if(r==null||!r.time().equals(l.transaction().time())||!Objects.equals(r.gate().officialCents(),l.officialCents())||!r.road().equals(p.road())||!r.km().equals(String.format(Locale.forLanguageTag("pt-BR"),"%.3f",p.kmMeters()/1000.0))||!r.plaza().equals(p.name()+" ("+p.municipality()+"/"+p.state()+")")||!a.reportRows().contains(r.gate()))return Verdict.REJECTED;
  }
  return Verdict.VERIFIED;
 }
}
