package br.com.pontopedagio.core;
import java.util.*;import java.io.IOException;import java.time.LocalDate;
/** ARGOS reports typed defects; NEXUS requests only missing evidence, never changes transactions. */
public final class CorrectiveResearch {
 private CorrectiveResearch(){}
 public enum Owner{CARTOGRAFO,PESQUISADOR,NEXUS}
 public enum Kind{GEOGRAPHY,COVERAGE,TARIFF,CONFLICT,ASSOCIATION}
 public record Task(Owner owner,Kind kind,String transactionId,String plazaId,LocalDate date,String category,String scope){}
 public record Inputs(Map<String,StatementAudit.Geography> geography,List<Pesquisador.Evidence> evidence,boolean coverage){
  public Inputs{geography=Map.copyOf(geography);evidence=List.copyOf(evidence);}
 }
 public record Delta(Map<String,StatementAudit.Geography> geography,List<Pesquisador.Evidence> evidence){
  public Delta{geography=Map.copyOf(geography);evidence=List.copyOf(evidence);}
 }
 public interface Specialist{Delta investigate(List<Task> tasks)throws IOException;}
 public record Result(PontoLoop.State state,Inputs inputs,StatementAudit.Result audit,List<Task> tasks,int requests){public Result{tasks=List.copyOf(tasks);}}
 public static List<Task> tasks(List<StatementReview.Candidate> selection,Inputs input,String category){
  var out=new ArrayList<Task>();var ids=new HashSet<String>();var fingerprints=new HashSet<String>();
  if(!input.coverage())out.add(new Task(Owner.NEXUS,Kind.COVERAGE,"","",null,category,""));
  if(selection.isEmpty())out.add(new Task(Owner.NEXUS,Kind.ASSOCIATION,"","",null,category,""));
  for(var c:selection){var t=c.transaction();var date=t.time().toLocalDate();String id=t.id();
   if(!ids.add(id)||!fingerprints.add(AssociationLedger.fingerprint(t))||c.decision().status()==Association.Status.INCOMPATIVEL||t.kind()==Extractor.Kind.NON_TOLL||t.debitCents()<0){out.add(new Task(Owner.NEXUS,Kind.ASSOCIATION,id,"",date,category,""));continue;}
   var g=input.geography().get(id);
   if(g==null||!g.reviewed()||g.proof().isBlank()){out.add(new Task(Owner.CARTOGRAFO,Kind.GEOGRAPHY,id,"",date,category,""));continue;}
   var p=g.crossing().plaza();var d=Pesquisador.validate(g.crossing(),category,date,input.evidence(),g.scope());
   if(d.status()!=Pesquisador.Status.VALIDATED)out.add(new Task(Owner.PESQUISADOR,d.status()==Pesquisador.Status.CONFLICT?Kind.CONFLICT:Kind.TARIFF,id,p.id(),date,category,g.scope()));
  }
  if(!ids.containsAll(input.geography().keySet()))out.add(new Task(Owner.NEXUS,Kind.ASSOCIATION,"","",null,category,""));
  return List.copyOf(out);
 }
 public static Result run(List<StatementReview.Candidate> selection,String category,Inputs initial,Specialist cartographer,Specialist researcher,java.util.function.BooleanSupplier current,int budget){
  if(budget<0||budget>6)throw new IllegalArgumentException("Limite de correção");
  selection=List.copyOf(selection);Inputs input=initial;int requests=0;
  while(true){
   if(!current.getAsBoolean())return new Result(PontoLoop.State.OBSOLETE,input,null,List.of(),requests);
   var audit=StatementAudit.evaluate(selection,input.geography(),input.evidence(),category,input.coverage());var pending=tasks(selection,input,category);
   if(SpecialistLoops.argos(selection,audit))return new Result(PontoLoop.State.SUCCESS,input,audit,List.of(),requests);
   if(pending.isEmpty()||pending.stream().anyMatch(t->t.owner()==Owner.NEXUS||t.kind()==Kind.CONFLICT))return new Result(PontoLoop.State.BLOCKED,input,audit,pending,requests);
   if(requests>=budget)return new Result(PontoLoop.State.EXHAUSTED,input,audit,pending,requests);
   // Geography must precede tariff research. A provider cannot mark an unconfirmed route as reviewed.
   Owner owner=pending.stream().anyMatch(t->t.owner()==Owner.CARTOGRAFO)?Owner.CARTOGRAFO:Owner.PESQUISADOR;
   var scoped=pending.stream().filter(t->t.owner()==owner).toList();var provider=owner==Owner.CARTOGRAFO?cartographer:researcher;
   if(provider==null)return new Result(PontoLoop.State.BLOCKED,input,audit,pending,requests);
   Delta delta;requests++;try{delta=provider.investigate(scoped);}catch(IOException e){return new Result(PontoLoop.State.BLOCKED,input,audit,pending,requests);}
   if(!current.getAsBoolean())return new Result(PontoLoop.State.OBSOLETE,input,null,pending,requests);
   var geo=new HashMap<>(input.geography());var evidence=new LinkedHashSet<>(input.evidence());
   if(delta==null)return new Result(PontoLoop.State.REJECTED,input,audit,pending,requests);
   if(owner==Owner.CARTOGRAFO){
    var allowed=new HashSet<String>();for(var t:scoped)allowed.add(t.transactionId());
    if(!delta.evidence().isEmpty()||!allowed.containsAll(delta.geography().keySet())||delta.geography().values().stream().anyMatch(StatementAudit.Geography::reviewed))return new Result(PontoLoop.State.REJECTED,input,audit,pending,requests);
    geo.putAll(delta.geography());
   }else{
    if(!delta.geography().isEmpty()||delta.evidence().stream().anyMatch(e->scoped.stream().noneMatch(t->t.plazaId().equals(e.plazaId())&&t.category().equals(e.category())&&!t.date().isBefore(e.from())&&t.date().isBefore(e.untilExclusive())&&t.scope().equals(e.scope()))))return new Result(PontoLoop.State.REJECTED,input,audit,pending,requests);
    evidence.addAll(delta.evidence());
   }
   var next=new Inputs(geo,new ArrayList<>(evidence),input.coverage());
   if(next.equals(input))return new Result(PontoLoop.State.STALLED,input,audit,pending,requests);
   input=next;
   // New geographic hypotheses require driver confirmation; cannot self-certify or replace real passage.
   if(owner==Owner.CARTOGRAFO)return new Result(PontoLoop.State.BLOCKED,input,StatementAudit.evaluate(selection,input.geography(),input.evidence(),category,input.coverage()),tasks(selection,input,category),requests);
  }
 }
}
