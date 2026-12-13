package br.com.pontopedagio.core;
import java.time.*;
import java.util.*;
/** Observed chronological sequence, not a reconstructed route. No inferred tolls or times. */
public final class StatementJourney {
 private StatementJourney(){}
 public enum Status { CANDIDATE, AMBIGUOUS, PENDING }
 public record Passage(Extractor.Transaction transaction,StatementGeography.Result match,Cartografo.Direction directionHint){}
 public record Leg(String fromId,String toId,Integer kmDelta,Long elapsedSeconds,String reason){}
 public record Result(Status status,List<Passage> passages,List<Leg> legs,List<String> warnings){
  public Result{passages=List.copyOf(passages);legs=List.copyOf(legs);warnings=List.copyOf(warnings);}
 }
 private static NationalPlazaCatalog.Plaza unique(StatementGeography.Result r){return r.status()==StatementGeography.Status.CANDIDATE&&r.candidates().size()==1?r.candidates().get(0):null;}
 public static Result analyze(List<Extractor.Transaction> transactions,List<StatementGeography.Result> matches){
  var indexed=new HashMap<String,StatementGeography.Result>();for(var m:matches)if(indexed.put(m.transactionId(),m)!=null)throw new IllegalArgumentException("Identificação duplicada");
  var seen=new HashSet<String>();var ordered=new ArrayList<>(transactions);for(var t:ordered)if(!seen.add(t.id())||!indexed.containsKey(t.id()))throw new IllegalArgumentException("Passagem sem correspondência ou duplicada");
  if(indexed.size()!=ordered.size())throw new IllegalArgumentException("Correspondência excedente");
  ordered.sort(Comparator.comparing(Extractor.Transaction::time).thenComparing(Extractor.Transaction::id));
  var passages=new ArrayList<Passage>();var legs=new ArrayList<Leg>();var warnings=new ArrayList<String>();boolean ambiguous=false,pending=ordered.isEmpty();
  for(var t:ordered){
   var m=indexed.get(t.id());var p=unique(m);
   if(p==null){if(m.status()==StatementGeography.Status.AMBIGUOUS)ambiguous=true;else pending=true;}
   else if(p.status()!=NationalPlazaCatalog.Status.ACTIVE||p.deactivation()!=null){pending=true;warnings.add(t.id()+": situação histórica precisa ser confirmada.");}
   String direction=StatementGeography.explicit(t.description(),"sentido");
   Cartografo.Direction hint=switch(direction){case "crescente"->Cartografo.Direction.CRESCENTE;case "decrescente"->Cartografo.Direction.DECRESCENTE;default->null;};
   if(p!=null&&hint!=null){String catalogDirection=StatementGeography.normalize(p.direction());if((catalogDirection.equals("crescente")||catalogDirection.equals("decrescente"))&&!catalogDirection.equals(direction)){pending=true;warnings.add(t.id()+": sentido declarado diverge do catálogo.");}}
   passages.add(new Passage(t,m,hint));
  }
  for(int i=1;i<passages.size();i++){
   var a=passages.get(i-1);var b=passages.get(i);var p=unique(a.match());var q=unique(b.match());
   long secs=Duration.between(a.transaction().time(),b.transaction().time()).getSeconds();
   Integer delta=null;String reason="Trecho não determinado; não inferir rodovia intermediária.";
   if(secs==0){pending=true;reason="Mesmo horário: ordem real não determinada.";}
   else if(p!=null&&q!=null&&p.road().equals(q.road())&&p.uf().equals(q.uf())&&p.referenceYear()!=null&&p.referenceYear().equals(q.referenceYear())){
    delta=q.kmMeters()-p.kmMeters();reason=delta==0?"Mesmo marco quilométrico; direção indeterminada.":"Variação de km observada; não comprova sentido da passagem nem distância percorrida.";
    if(delta!=0&&Math.abs((long)delta)*3600>secs*130000L){warnings.add("Intervalo curto para a variação de km: "+a.transaction().id()+" → "+b.transaction().id());pending=true;}
   }
   legs.add(new Leg(a.transaction().id(),b.transaction().id(),delta,secs,reason));
  }
  return new Result(pending?Status.PENDING:ambiguous?Status.AMBIGUOUS:Status.CANDIDATE,passages,legs,warnings);
 }
}
