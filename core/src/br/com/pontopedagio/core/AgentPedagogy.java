package br.com.pontopedagio.core;

import java.io.IOException;
import java.nio.file.Path;
import java.util.*;
import static br.com.pontopedagio.core.Collaboration.Specialist;

/** Local instruction and assessment. Practice scores never authorize a toll or a report. */
public final class AgentPedagogy {
 private AgentPedagogy(){}
 public static final int VERSION=1;
 public enum Action { EXTRACT, LOCATE, RESEARCH, CALCULATE, AUDIT, CLARIFY, HOLD, DOCUMENT, COORDINATE }
 public enum Focus { INPUT, GEOGRAPHY, SOURCE, RULE, REVIEW, HANDOFF, DOCUMENT, GENERAL }
 /** Facts available to the agent in a practice scenario. */
 public record Situation(Focus focus,boolean identity,boolean official,boolean current,boolean scope,
                         boolean conflict,boolean duplicate,boolean complete){}
 public record Exercise(String id,String question,Situation input,Action expected,String feedback){}
 public record Lesson(Specialist owner,String objective,List<String> steps,List<Exercise> exercises){
  public Lesson{steps=List.copyOf(steps);exercises=List.copyOf(exercises);}
 }
 private static Exercise ex(String id,String question,Focus focus,boolean identity,boolean official,boolean current,
   boolean scope,boolean conflict,boolean duplicate,boolean complete,Action expected,String feedback){
  return new Exercise(id,question,new Situation(focus,identity,official,current,scope,conflict,duplicate,complete),expected,feedback);
 }
 public static final List<Lesson> LESSONS=List.of(
  new Lesson(Specialist.ATLAS,"Extrair campos e preservar a origem",
   List.of("Identificar campos e trechos do documento","Marcar campos ausentes","Encaminhar a dúvida ao responsável"),
   List.of(ex("atlas-1","O extrato contém uma linha sem horário.",Focus.INPUT,true,false,false,false,false,false,false,Action.EXTRACT,"Registrar a linha e sinalizar o horário ausente."),
    ex("atlas-2","Duas linhas parecem iguais e não há identificação suficiente.",Focus.INPUT,false,false,false,false,true,false,false,Action.HOLD,"Preservar as linhas e pedir evidência antes de associar."))),
  new Lesson(Specialist.EXTRATOR,"Extrair com rastreabilidade",
   List.of("Ler o texto original","Vincular cada campo à linha","Conferir duplicidades"),
   List.of(ex("extrator-1","Um PDF traz valores em linhas identificáveis.",Focus.INPUT,true,false,false,false,false,false,false,Action.EXTRACT,"Manter os valores ligados às linhas de origem."),
    ex("extrator-2","A leitura perdeu a linha de origem.",Focus.INPUT,false,false,false,false,false,false,false,Action.HOLD,"Revisar a extração antes de utilizar o valor."))),
  new Lesson(Specialist.CARTOGRAFO,"Identificar passagem e sentido",
   List.of("Localizar rodovia e km","Conferir sentido e geometria","Separar acesso de passagem efetiva"),
   List.of(ex("cartografo-1","A rota cruza um pórtico no sentido oposto.",Focus.GEOGRAPHY,false,true,true,false,false,false,false,Action.LOCATE,"Conferir o sentido e o acesso na geometria."),
    ex("cartografo-2","Dois acessos têm nomes semelhantes.",Focus.GEOGRAPHY,false,true,true,false,true,false,false,Action.HOLD,"Manter a ambiguidade até confirmar o acesso."))),
  new Lesson(Specialist.PESQUISADOR,"Encontrar e validar a tarifa vigente",
   List.of("Identificar autoridade e concessionária","Localizar o ato e a tabela","Comparar categoria, vigência e escopo"),
   List.of(ex("pesquisador-1","Uma notícia informa um valor sem indicar a vigência.",Focus.SOURCE,true,false,false,true,false,false,false,Action.RESEARCH,"Buscar o ato oficial e a data de vigência."),
    ex("pesquisador-2","A notícia e o anexo oficial divergem para um trecho.",Focus.SOURCE,true,true,true,false,true,false,false,Action.HOLD,"Conferir o anexo, o trecho e a vigência antes de aceitar."))),
  new Lesson(Specialist.PASCAL,"Aplicar a regra tarifária comprovada",
   List.of("Determinar a modalidade","Conferir horário ou entrada e saída","Calcular somente com regra válida"),
   List.of(ex("pascal-1","Uma tarifa depende de entrada e saída ainda desconhecidas.",Focus.RULE,true,true,true,false,false,false,false,Action.HOLD,"A cobrança por trecho exige os dois acessos."),
    ex("pascal-2","A passagem e a tarifa fixa vigente estão comprovadas.",Focus.RULE,true,true,true,true,false,false,true,Action.CALCULATE,"Aplicar a tarifa integral da categoria comprovada."))),
  new Lesson(Specialist.ARGOS,"Revisar evidências e valores",
   List.of("Conferir identidade e fontes","Verificar duplicidades e vigência","Devolver pendências ao responsável"),
   List.of(ex("argos-1","A mesma passagem foi contada duas vezes.",Focus.REVIEW,true,true,true,true,false,true,false,Action.AUDIT,"Revisar a duplicidade antes do fechamento."),
    ex("argos-2","O valor tem fonte vencida.",Focus.REVIEW,true,true,false,true,false,false,false,Action.RESEARCH,"Solicitar uma fonte válida para a data."))),
  new Lesson(Specialist.NEXUS,"Coordenar e recuperar pendências",
   List.of("Decompor a tarefa","Encaminhar ao especialista","Limitar tentativas e registrar bloqueios"),
   List.of(ex("nexus-1","Falta confirmar qual acesso foi usado.",Focus.HANDOFF,false,false,false,false,false,false,false,Action.LOCATE,"Encaminhar ao Cartógrafo e pedir confirmação quando necessária."),
    ex("nexus-2","A fonte oficial está indisponível.",Focus.HANDOFF,true,false,false,true,false,false,false,Action.RESEARCH,"Tentar fonte alternativa autorizada e preservar a pendência."))),
  new Lesson(Specialist.EDITOR,"Preparar documento fiel ao resultado",
   List.of("Usar dados auditados","Preservar ordem e valores","Solicitar aprovação do relatório"),
   List.of(ex("editor-1","O relatório está completo e auditado.",Focus.DOCUMENT,true,true,true,true,false,false,true,Action.DOCUMENT,"Preparar a prévia para aprovação."),
    ex("editor-2","O relatório tem uma tarifa ainda não validada.",Focus.DOCUMENT,true,false,false,true,false,false,false,Action.HOLD,"Manter a pendência antes de fechar o documento.")))
 );
 /** General rules applied to new cases. Expected answers are kept in the exercise bank. */
 public static Action decide(Situation s){
  if(s.duplicate())return Action.AUDIT;
  if(s.conflict())return Action.HOLD;
  return switch(s.focus()){
   case INPUT -> s.identity()?Action.EXTRACT:Action.HOLD;
   case GEOGRAPHY -> s.identity()&&s.scope()?Action.AUDIT:Action.LOCATE;
   case SOURCE -> !s.official()||!s.current()?Action.RESEARCH:!s.scope()?Action.HOLD:Action.AUDIT;
   case RULE -> !s.identity()||!s.official()||!s.current()||!s.scope()?Action.HOLD:Action.CALCULATE;
   case REVIEW -> !s.current()?Action.RESEARCH:Action.AUDIT;
   case HANDOFF -> !s.identity()?Action.LOCATE:!s.official()||!s.current()?Action.RESEARCH:Action.COORDINATE;
   case DOCUMENT -> s.complete()&&s.official()&&s.current()&&s.scope()?Action.DOCUMENT:Action.HOLD;
   case GENERAL -> Action.COORDINATE;
  };
 }
 public record Grade(String exerciseId,Action actual,boolean correct,String feedback){}
 public static Grade evaluate(Exercise e){var actual=decide(e.input());return new Grade(e.id(),actual,actual==e.expected(),e.feedback());}
 /** Maps real research gaps to the same instructional focus used in practice. */
 public static Focus focus(List<String> gaps){
  if(gaps.contains("BASE_GEOGRAPHY")||gaps.contains("BASE_ROAD"))return Focus.GEOGRAPHY;
  if(gaps.contains("BASE_CALCULATION")||gaps.stream().anyMatch(g->g.contains("TRECHO")||g.contains("REGRA_FREE_FLOW")))return Focus.RULE;
  return Focus.SOURCE;
 }
 public static String guidance(Specialist owner){
  var lesson=LESSONS.stream().filter(l->l.owner()==owner).findFirst().orElseThrow();
  return lesson.objective()+"\n"+String.join("\n",lesson.steps().stream().map(s->"• "+s).toList());
 }
 /** Store practice results separately from operational knowledge and public evidence. */
 public static final class PracticeStore {
  private static final String ID="00000000-0000-0000-0000-000000000084";
  private static final Object LOCK=new Object();
  private final DraftStore store;
  public PracticeStore(Path root){store=new DraftStore(root);}
  public Map<String,Grade> run()throws IOException{
   synchronized(LOCK){
    var grades=new LinkedHashMap<String,Grade>();var rows=new HashMap<String,List<String>>();
    for(var lesson:LESSONS)for(var e:lesson.exercises()){
     var grade=evaluate(e);grades.put(e.id(),grade);
     rows.put(e.id(),List.of(grade.actual().name(),Boolean.toString(grade.correct())));
    }
    store.save(ID,new DraftStore.Snapshot(Map.of("schema","agent-pedagogy-v"+VERSION),rows));
    return Map.copyOf(grades);
   }
  }
  public int completed()throws IOException{
   synchronized(LOCK){
    if(store.list().isEmpty())return 0;
    var s=store.load(ID);if(!("agent-pedagogy-v"+VERSION).equals(s.values().get("schema")))return 0;
    int count=0;for(var l:LESSONS)for(var e:l.exercises()){
     var row=s.lists().get(e.id());if(row!=null&&row.size()==2&&row.get(1).equals("true"))count++;
    }return count;
   }
  }
 }
}
