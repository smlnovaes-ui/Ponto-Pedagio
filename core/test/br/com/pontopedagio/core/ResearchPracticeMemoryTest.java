package br.com.pontopedagio.core;
import java.nio.file.*;
import java.net.URI;
import java.util.*;

public class ResearchPracticeMemoryTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("research-practice");
  try{
   var memory=new ResearchPracticeMemory(dir);var uri=URI.create("https://www.gov.br/antt/test");
   var result=new TollResearchTraining.Result(TollResearchTraining.Outcome.LEADS_FOUND,List.of(),
    List.of(new TollResearchTraining.Attempt(TollResearchTraining.Strategy.REGULATOR,uri,"indício")));
   UUID event=UUID.randomUUID();var focus=AgentPedagogy.Focus.SOURCE;
   memory.observe(event,focus,result,Set.of());check(memory.ranks(focus).isEmpty());
   memory.observe(event,focus,result,Set.of(uri));memory.observe(event,focus,result,Set.of(uri));
   check(new ResearchPracticeMemory(dir).ranks(focus).get(TollResearchTraining.Strategy.REGULATOR)==1);
   check(memory.ranks(AgentPedagogy.Focus.GEOGRAPHY).isEmpty());
  }finally{try(var paths=Files.walk(dir)){for(var p:paths.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
  System.out.println("Feedback local de pesquisa aprovado");
 }
}
