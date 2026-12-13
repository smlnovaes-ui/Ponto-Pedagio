package br.com.pontopedagio.core;
import java.util.*;
import java.io.IOException;
/** Bounded adaptive loop. Each strategy is attempted once; only external verification can finish it. */
public final class PontoLoop{
 private PontoLoop(){}
 public enum State{SUCCESS,BLOCKED,STALLED,EXHAUSTED,REJECTED,OBSOLETE}
 public enum Check{ACCEPT,RETRY,BLOCK,REJECT}
 public interface Action<T>{T run()throws IOException;}
 public interface Verifier<T>{Check check(T result);}
 public record Strategy<T>(String id,Action<T> work){public Strategy{if(id==null||id.isBlank())throw new IllegalArgumentException("Estratégia sem ID");Objects.requireNonNull(work);}}
 public record Attempt(String strategy,Check check){}
 public record Result<T>(State state,T value,List<Attempt> attempts){public Result{attempts=List.copyOf(attempts);}}
 public static <T> Result<T> run(List<Strategy<T>> strategies,int budget,Verifier<T> verifier,java.util.function.BooleanSupplier current){
  return run(strategies,budget,verifier,current,null);
 }
 public interface Observer {void checkpoint(String stage,List<Attempt> attempts);}
 public static <T> Result<T> run(List<Strategy<T>> strategies,int budget,Verifier<T> verifier,java.util.function.BooleanSupplier current,Observer observer){
  if(budget<1||budget>8||strategies.size()>8)throw new IllegalArgumentException("Limite de tentativas");
  var ids=new HashSet<String>();for(var s:strategies)if(!ids.add(s.id()))throw new IllegalArgumentException("Estratégia repetida");
  var trace=new ArrayList<Attempt>();if(observer!=null)observer.checkpoint("RUNNING",List.of());T last=null;var results=new HashSet<T>();
  for(var s:strategies){
   if(!current.getAsBoolean())return finish(State.OBSOLETE,null,trace,observer);
   if(trace.size()>=budget)return finish(State.EXHAUSTED,last,trace,observer);
   T value;try{value=s.work().run();}catch(IOException e){trace.add(new Attempt(s.id(),Check.RETRY));if(observer!=null)observer.checkpoint("RUNNING",List.copyOf(trace));continue;}
   if(!current.getAsBoolean())return finish(State.OBSOLETE,null,trace,observer);
   Check c=Objects.requireNonNull(verifier.check(value));trace.add(new Attempt(s.id(),c));if(observer!=null)observer.checkpoint("RUNNING",List.copyOf(trace));last=value;
   if(c==Check.ACCEPT)return finish(State.SUCCESS,value,trace,observer);
   if(c==Check.REJECT)return finish(State.REJECTED,null,trace,observer);
   if(c==Check.BLOCK)return finish(State.BLOCKED,value,trace,observer);
   if(!results.add(value))return finish(State.STALLED,last,trace,observer);
  }
  return finish(State.EXHAUSTED,last,trace,observer);
 }
 private static <T> Result<T> finish(State state,T value,List<Attempt> trace,Observer observer){if(observer!=null)observer.checkpoint(state.name(),List.copyOf(trace));return new Result<>(state,value,trace);}
}
