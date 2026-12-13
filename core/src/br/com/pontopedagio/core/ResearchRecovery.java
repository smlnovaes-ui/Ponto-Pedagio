package br.com.pontopedagio.core;
import java.util.*;
/** Recovery is advisory; a driver's answer never certifies geographic or tariff evidence. */
public final class ResearchRecovery {
 private ResearchRecovery(){}
 public enum Cause { UNAVAILABLE, ROUTE, DOCUMENT, TARIFF }
 public enum Action { RETRY, ROUTE_HINT, DOCUMENT, WAIT }
 public record Advice(Cause cause,String message,List<Action> actions){public Advice{actions=List.copyOf(actions);}}
 public static Advice advise(Cause cause,boolean routeAnswered,boolean documentAvailable){
  return switch(cause){
   case UNAVAILABLE -> new Advice(cause,"A pesquisa não pôde ser concluída. Preserve o atendimento e tente novamente quando a fonte estiver disponível.",List.of(Action.RETRY,Action.WAIT));
   case ROUTE -> new Advice(cause,routeAnswered?"O percurso informado ainda não permite identificar as praças. Envie um extrato ou comprovante para confirmar.":"Quais rodovias, cidades ou acessos você lembra ter utilizado?",routeAnswered?List.of(Action.DOCUMENT,Action.WAIT):List.of(Action.ROUTE_HINT,Action.DOCUMENT,Action.WAIT));
   case DOCUMENT -> new Advice(cause,"Não foi possível estabelecer as passagens deste atendimento. "+(documentAvailable?"Envie extrato complementar ou comprovante.":"É necessário um extrato ou comprovante para concluir esta validação."),List.of(Action.DOCUMENT,Action.WAIT));
   case TARIFF -> new Advice(cause,"Não foi possível validar a tarifa integral vigente. Um comprovante pode ajudar na pesquisa, mas não substitui a fonte oficial.",List.of(Action.RETRY,Action.DOCUMENT,Action.WAIT));
  };
 }
 /** Narrows existing candidates only, never invents a match or changes original records. */
 public static List<NationalPlazaCatalog.Plaza> narrow(StatementGeography.Result result,String routeHint){
  var roads=StatementGeography.hints(routeHint).roads();
  if(roads.isEmpty())return result.candidates();
  return result.candidates().stream().filter(p->roads.contains(p.road())).collect(java.util.stream.Collectors.toList());
 }
 public static Cause classify(StatementInvestigation.Result result){
  if(result.matches().isEmpty())return Cause.DOCUMENT;
  if(result.matches().stream().anyMatch(m->m.status()!=StatementGeography.Status.CANDIDATE))return Cause.ROUTE;
  if(result.discoveries().stream().anyMatch(d->d.status()==StatementInvestigation.Status.UNAVAILABLE||d.status()==StatementInvestigation.Status.LIMIT))return Cause.UNAVAILABLE;
  return Cause.TARIFF;
 }
}
