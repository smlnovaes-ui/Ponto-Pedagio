package br.com.pontopedagio.core;
import java.math.BigInteger;
import java.util.*;
import static br.com.pontopedagio.core.SpecialistKnowledge.Verdict;
/** Independent structural and arithmetic checks. Never certifies historical tariffs or actual travel. */
public final class OperationalEvaluator {
 private OperationalEvaluator(){}
 public static Verdict discovery(List<Extractor.Transaction> input,StatementInvestigation.Result result){
  var ids=new HashSet<String>();for(var t:input)if(!ids.add(t.id()))return Verdict.REJECTED;
  var seen=new HashSet<String>();var concessions=new HashSet<String>();
  for(var m:result.matches()){
   if(!ids.contains(m.transactionId())||!seen.add(m.transactionId()))return Verdict.REJECTED;
   for(var p:m.candidates())concessions.add(NationalPlazaCatalog.norm(p.concession()));
  }
  if(!seen.equals(ids))return Verdict.REJECTED;
  boolean found=false,pending=concessions.isEmpty();
  var discovered=new HashSet<String>();
  for(var d:result.discoveries()){
   String name=NationalPlazaCatalog.norm(d.concession());if(!concessions.contains(name)||!discovered.add(name))return Verdict.REJECTED;
   if(d.status()!=StatementInvestigation.Status.DISCOVERED){pending=true;continue;}
   if(d.sources().isEmpty())return Verdict.REJECTED;
   for(var l:d.sources()){
    if(!SourceDiscovery.allowed(l.discoveredFrom()))return Verdict.REJECTED;
    if(l.kind()==SourceDiscovery.Kind.OPERATOR_LINK){if(!"https".equals(l.url().getScheme())||l.url().getHost()==null||l.url().getUserInfo()!=null)return Verdict.REJECTED;continue;}
    if(l.kind()==SourceDiscovery.Kind.CONCESSION||!SourceDiscovery.allowed(l.url())||!l.url().getPath().startsWith(l.discoveredFrom().getPath().replaceFirst("/$","")+"/"))return Verdict.REJECTED;
    found=true;
   }
  }
  return found&&!pending&&discovered.equals(concessions)?Verdict.VERIFIED:Verdict.PENDING;
 }
 public static Verdict total(StatementAudit.Result a){
  BigInteger debit=BigInteger.ZERO,verified=BigInteger.ZERO;var ids=new HashSet<String>();
  for(var l:a.lines()){
   if(!ids.add(l.transaction().id())||l.transaction().debitCents()<0)return Verdict.REJECTED;
   debit=debit.add(BigInteger.valueOf(l.transaction().debitCents()));
   if(l.officialCents()!=null){
    if(l.officialCents()<0||l.differenceCents()==null||!BigInteger.valueOf(l.officialCents()).subtract(BigInteger.valueOf(l.transaction().debitCents())).equals(BigInteger.valueOf(l.differenceCents())))return Verdict.REJECTED;
    verified=verified.add(BigInteger.valueOf(l.officialCents()));
   }else if(l.differenceCents()!=null)return Verdict.REJECTED;
  }
  if(!debit.equals(BigInteger.valueOf(a.debitCents()))||!verified.equals(BigInteger.valueOf(a.verifiedSubtotal())))return Verdict.REJECTED;
  if(!a.ready())return Verdict.PENDING;
  if(a.lines().isEmpty()||a.differenceCents()==null||!verified.equals(BigInteger.valueOf(a.reimbursementCents()))||!verified.subtract(debit).equals(BigInteger.valueOf(a.differenceCents()))||a.reportRows().size()!=a.lines().size())return Verdict.REJECTED;
  var rows=new HashMap<String,Long>();for(var row:a.reportRows())if(row.officialCents()==null||rows.put(row.id(),row.officialCents())!=null)return Verdict.REJECTED;
  for(var l:a.lines())if(l.officialCents()==null||!Objects.equals(rows.get(l.transaction().id()),l.officialCents()))return Verdict.REJECTED;
  return Verdict.VERIFIED;
 }
}
