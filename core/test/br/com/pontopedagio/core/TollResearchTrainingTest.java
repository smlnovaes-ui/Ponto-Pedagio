package br.com.pontopedagio.core;

import java.net.URI;
import java.time.*;
import java.util.*;

public class TollResearchTrainingTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  var t=new NationalTollCatalog.Toll("test","Monte Sião","EPR Sul de Minas","MG-459","MG","Monte Sião",12750,
   "","","ARTEMIG","","Free Flow","Ativa",Map.of(),null,null,NationalTollCatalog.SourceKind.AUXILIARY,"",Instant.EPOCH);
  var task=new TollResearchTraining.Task(t,List.of("LOCALIZACAO_AUSENTE"),LocalDate.of(2026,12,18));
  var fetched=new ArrayList<URI>();var inspected=new ArrayList<URI>();
  var result=TollResearchTraining.search(task,u->{
   fetched.add(u);
   if(u.getHost().equals("artemig.mg.gov.br"))
    return new TollResearchTraining.Page(u,"<a href='/wp-content/uploads/2026/tarifa-mg-459.pdf'>Tarifa MG-459</a>"+
     "<a href='https://evil.example/tarifa'>Tarifa MG-459</a>",true,new byte[]{1});
   if(u.getHost().equals("eprsuldeminas.com.br"))return new TollResearchTraining.Page(u,
    "EPR Sul de Minas tarifa MG-459",false,new byte[]{1});
   throw new java.io.IOException();
  },(toll,page)->inspected.add(page.url()),8);
  check(result.outcome()==TollResearchTraining.Outcome.LEADS_FOUND);
  check(fetched.stream().noneMatch(u->u.getHost().equals("evil.example")));
  check(fetched.stream().anyMatch(u->u.getPath().endsWith(".pdf")));
  check(!inspected.isEmpty()&&result.attempts().stream().anyMatch(a->a.strategy()==TollResearchTraining.Strategy.LINKED_DOCUMENTS));
  var priorUrl=URI.create("https://eprsuldeminas.com.br/operacoes/");
  var priorResult=TollResearchTraining.search(task,u->{throw new java.io.IOException();},(a,b)->{},2,
   List.of(priorUrl,URI.create("https://evil.example/tarifa")));
  check(priorResult.attempts().size()==2&&priorResult.attempts().get(1).url().equals(priorUrl));
  var geoTask=new TollResearchTraining.Task(t,List.of("BASE_GEOGRAPHY"),LocalDate.of(2026,12,18));
  var geoResult=TollResearchTraining.search(geoTask,u->new TollResearchTraining.Page(u,
   "EPR Sul de Minas MG-459 localização coordenadas",false,new byte[]{1}),(a,b)->{},1);
  check(geoResult.attempts().get(0).strategy()==TollResearchTraining.Strategy.GEOGRAPHIC);
  check(geoResult.outcome()==TollResearchTraining.Outcome.LEADS_FOUND);
  var failed=TollResearchTraining.search(task,u->{throw new java.io.IOException();},(a,b)->{},8);
  check(failed.outcome()==TollResearchTraining.Outcome.SOURCE_UNAVAILABLE);
  check(!TollResearchTraining.allowed(URI.create("https://www.gov.br.evil.example/antt/")));
  try{TollResearchTraining.search(task,u->null,(a,b)->{},0);throw new AssertionError();}catch(IllegalArgumentException expected){}
  System.out.println("Pesquisa orientada e alternativas aprovadas");
 }
}
