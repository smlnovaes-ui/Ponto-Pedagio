package br.com.pontopedagio.core;
import java.net.URI;
import java.nio.file.*;
import java.time.*;
import java.util.*;

public class InvestigationMemoryTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 static class MutableClock extends Clock{
  Instant now=Instant.parse("2026-12-18T12:00:00Z");
  public ZoneId getZone(){return ZoneOffset.UTC;}public Clock withZone(ZoneId z){return this;}public Instant instant(){return now;}
 }
 static TollResearchTraining.Task task(String road){
  var t=new NationalTollCatalog.Toll("public","Praça","Operadora",road,"SP","",123000,"","","ARTESP","Ambos",
   "Praça física","Ativa",Map.of(),null,null,NationalTollCatalog.SourceKind.AUXILIARY,"",Instant.EPOCH);
  return new TollResearchTraining.Task(t,List.of("BASE_TARIFF"),LocalDate.of(2026,12,18));
 }
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("investigation");var clock=new MutableClock();
  try{
   var m=new InvestigationMemory(dir,clock);var url=URI.create("https://www.artesp.sp.gov.br/ato");
   var privateUrl=URI.create("https://www.artesp.sp.gov.br/ato?private=secret");
   var result=new TollResearchTraining.Result(TollResearchTraining.Outcome.LEADS_FOUND,List.of(),List.of(
    new TollResearchTraining.Attempt(TollResearchTraining.Strategy.REGULATOR,url,"indício"),
    new TollResearchTraining.Attempt(TollResearchTraining.Strategy.OPERATOR,privateUrl,"indício")));
   UUID id=UUID.randomUUID();var e=m.capture(id,task("SP-070"),result,InvestigationMemory.Verdict.ACCEPTED,Set.of(url,privateUrl));
   check(e.steps().get(1).source().isEmpty());m.remember(e);m.remember(e);
   check(m.recent().size()==1&&m.suggest(task("SP-070")).equals(List.of(url)));
   check(m.suggest(task("SP-150")).equals(List.of(url))); // same public concession and focus
   check(m.requestReview(id)&&m.suggest(task("SP-070")).isEmpty()&&m.cautions(task("SP-070")).contains(url));
   clock.now=clock.now.plus(Duration.ofDays(31));check(m.recent().isEmpty());
   var unavailable=new TollResearchTraining.Result(TollResearchTraining.Outcome.SOURCE_UNAVAILABLE,List.of(),List.of(
    new TollResearchTraining.Attempt(TollResearchTraining.Strategy.REGULATOR,url,"indisponível")));
   m.remember(m.capture(UUID.randomUUID(),task("SP-070"),unavailable,InvestigationMemory.Verdict.UNAVAILABLE,Set.of()));
   check(m.suggest(task("SP-070")).isEmpty());clock.now=clock.now.plus(Duration.ofHours(7));check(m.recent().isEmpty());
   m.clear();check(new InvestigationMemory(dir,clock).recent().isEmpty());
  }finally{try(var paths=Files.walk(dir)){for(var p:paths.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
  System.out.println("Memória de investigações · privacidade, revisão, recuperação e expiração aprovadas");
 }
}
