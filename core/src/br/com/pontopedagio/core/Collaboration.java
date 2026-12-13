package br.com.pontopedagio.core;

import java.util.*;

/** NEXUS-owned, in-memory inter-module contract. No external provider or report authorization. */
public final class Collaboration {
 private Collaboration(){}
 public enum Specialist { NEXUS,ATLAS,EXTRATOR,CARTOGRAFO,PESQUISADOR,PASCAL,ARGOS,EDITOR }
 public enum Step {
  INPUT(Specialist.ATLAS), EXTRACT(Specialist.EXTRATOR,INPUT),
  ROUTE(Specialist.CARTOGRAFO,EXTRACT), TARIFF(Specialist.PESQUISADOR,ROUTE),
  CALCULATE(Specialist.PASCAL,TARIFF), AUDIT(Specialist.ARGOS,CALCULATE),
  PREVIEW(Specialist.EDITOR,AUDIT);
  public final Specialist owner; final List<Step> requires;
  Step(Specialist owner,Step... requires){this.owner=owner;this.requires=List.of(requires);}
 }
 public record Context(String driverId,String appointmentId,long revision){
  public Context {if(driverId==null||driverId.isBlank()||appointmentId==null||appointmentId.isBlank()||revision<0)throw new IllegalArgumentException("Contexto inválido");}
 }
 public record Request(Context context,Step step,UUID token,int attempt){ }
 public enum Outcome { SUCCESS,PENDING,FAILURE }
 public record Result(Request request,Specialist producer,Outcome outcome,List<String> evidenceIds,String detail){
  public Result {Objects.requireNonNull(request);Objects.requireNonNull(producer);Objects.requireNonNull(outcome);evidenceIds=List.copyOf(evidenceIds);Objects.requireNonNull(detail);
   if(evidenceIds.stream().anyMatch(String::isBlank))throw new IllegalArgumentException("Evidência vazia");}
 }
 public static final class Run {
  private Context context;
  private SpecialistExchange exchange;
  private final EnumMap<Step,Result> results=new EnumMap<>(Step.class);
  private final EnumMap<Step,Request> active=new EnumMap<>(Step.class);
  private final EnumMap<Step,Integer> attempts=new EnumMap<>(Step.class);
  private final int maxAttempts;
  public Run(Context context,int maxAttempts){this.context=Objects.requireNonNull(context);this.exchange=new SpecialistExchange(context);if(maxAttempts<1||maxAttempts>5)throw new IllegalArgumentException("Limite inválido");this.maxAttempts=maxAttempts;}
  public synchronized Context context(){return context;}
  public synchronized SpecialistExchange exchange(){return exchange;}
  public synchronized Map<Step,Result> snapshot(){return Map.copyOf(results);}
  public synchronized Request start(Step step){
   Objects.requireNonNull(step);
   if(active.containsKey(step)||successful(step)||step.requires.stream().anyMatch(s->!successful(s)))throw new IllegalStateException("Etapa indisponível");
   int attempt=attempts.getOrDefault(step,0)+1;if(attempt>maxAttempts)throw new IllegalStateException("Limite de tentativas");
   Request r=new Request(context,step,UUID.randomUUID(),attempt);attempts.put(step,attempt);active.put(step,r);return r;
  }
  private boolean successful(Step s){return results.containsKey(s)&&results.get(s).outcome()==Outcome.SUCCESS;}
  public synchronized boolean accept(Result r){
   Objects.requireNonNull(r);Request q=r.request();
   if(!context.equals(q.context())||q.step()==null||!q.equals(active.get(q.step()))||q.step().owner!=r.producer())return false;
   if(r.outcome()==Outcome.SUCCESS&&r.evidenceIds().isEmpty())return false;
   active.remove(q.step());results.put(q.step(),r);return true;
  }
  /** All old async results are invalidated when the source attendance changes. */
  public synchronized void revise(long revision){
   if(revision<=context.revision())throw new IllegalArgumentException("Revisão deve avançar");
   context=new Context(context.driverId(),context.appointmentId(),revision);active.clear();results.clear();attempts.clear();exchange.close();exchange=new SpecialistExchange(context);
  }
  /** Consider the interop sequence complete, NOT a permission to issue or share a PDF. */
  public synchronized boolean sequenceComplete(){return successful(Step.PREVIEW);}
 }
}
