package br.com.pontopedagio.core;
import java.time.*;
import java.util.*;
/** Observed transaction dates, never a guarantee of complete statement coverage. */
public final class StatementCoverage {
 private StatementCoverage(){}
 public record Coverage(LocalDate first,LocalDate last,int onDate,int withinWindow,boolean dateOutsideObservedRange){}
 public static Coverage inspect(Extractor.Statement s,LocalDate start,LocalDate end){
  if(start==null||end!=null&&end.isBefore(start))throw new IllegalArgumentException("Período inválido");
  LocalDate first=null,last=null;int on=0,within=0;
  for(var t:s.transactions())if(t.kind()!=Extractor.Kind.NON_TOLL&&t.debitCents()>=0){
   LocalDate d=t.time().toLocalDate();if(first==null||d.isBefore(first))first=d;if(last==null||d.isAfter(last))last=d;
   if(d.equals(start))on++;if(!d.isBefore(start)&&(end==null||!d.isAfter(end)))within++;
  }
  return new Coverage(first,last,on,within,first==null||start.isBefore(first)||start.isAfter(last));
 }
 /** Keep originals and all within-document occurrences; collapse exact cross-document copies only. */
 public static Extractor.Statement merge(List<String> documents){
  var originals=new LinkedHashSet<>(documents);var seen=new HashSet<String>();var rows=new ArrayList<Extractor.Transaction>();var unresolved=new ArrayList<Integer>();var raw=new StringBuilder();int offset=0;
  for(String doc:originals){
   var s=ImportReview.parse(doc);var current=new HashSet<String>();
   for(var t:s.transactions()){
    String key=AssociationLedger.fingerprint(t);
    boolean strong=t.plate().length()==7;
    if(!strong||!seen.contains(key))rows.add(new Extractor.Transaction(t.id(),t.received(),t.time(),t.vehicle(),t.plate(),t.description(),t.debitCents(),t.kind(),t.firstLine()+offset,t.lastLine()+offset,t.raw()));
    if(strong)current.add(key);
   }
   seen.addAll(current);for(int line:s.unresolvedLines())unresolved.add(line+offset);
   raw.append(doc).append('\n');offset+=doc.split("\\R",-1).length;
  }
  rows.sort(Comparator.comparing(Extractor.Transaction::time));return new Extractor.Statement(raw.toString(),rows,unresolved);
 }
}
