package br.com.pontopedagio.core;

import java.nio.file.*;
import java.util.*;

public class AgentPedagogyTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
  var owners=EnumSet.noneOf(Collaboration.Specialist.class);var ids=new HashSet<String>();
  for(var lesson:AgentPedagogy.LESSONS){
   check(owners.add(lesson.owner())&&!lesson.steps().isEmpty()&&lesson.exercises().size()>=2);
   for(var exercise:lesson.exercises()){
    check(ids.add(exercise.id()));var grade=AgentPedagogy.evaluate(exercise);
    if(!grade.correct())throw new AssertionError(exercise.id()+" "+grade.actual());
   }
  }
  check(owners.size()==Collaboration.Specialist.values().length);
  check(AgentPedagogy.focus(List.of("BASE_GEOGRAPHY"))==AgentPedagogy.Focus.GEOGRAPHY);
  check(AgentPedagogy.focus(List.of("BASE_CALCULATION"))==AgentPedagogy.Focus.RULE);
  Path dir=Files.createTempDirectory("pedagogy-test");
  try{
   var store=new AgentPedagogy.PracticeStore(dir);check(store.completed()==0);
   check(store.run().size()==16&&store.completed()==16);
   check(new AgentPedagogy.PracticeStore(dir).completed()==16);
  }finally{try(var paths=Files.walk(dir)){for(var p:paths.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
  System.out.println("Pedagogia dos agentes · 16 exercícios e persistência aprovados");
 }
}
