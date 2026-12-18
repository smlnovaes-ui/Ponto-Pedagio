package br.com.pontopedagio.core;

import java.time.*;
import java.util.*;

public class CoveragePriorityTest {
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 static NationalTollCatalog.Toll toll(String uf,String lat,String lon,String url){
  return new NationalTollCatalog.Toll(uf,uf,"Teste","BR-101",uf,"",1000,lat,lon,"","Ambos","Praça física","Ativa",
   Map.of(),null,null,NationalTollCatalog.SourceKind.OFFICIAL_STATE,url,Instant.parse("2026-12-17T12:00:00Z"));
 }
 public static void main(String[] args){
  var sp=toll("SP","-23.12345","-46.12345","https://www.artesp.sp.gov.br/a");
  var rj=toll("RJ","","","https://www.agetransp.rj.gov.br/a");
  var mg=toll("MG","-19.12345","-44.12345","https://artemig.mg.gov.br/a");
  var other=toll("PR","-24.12345","-49.12345","https://www.agepar.pr.gov.br/a");
  var c=new NationalTollCatalog.Catalog(List.of(other,rj,mg,sp),Instant.EPOCH,0,Set.of("SP","RJ","MG","PR"));
  check(CoveragePriority.rank(sp).compareTo(CoveragePriority.rank(other))<0);
  check(CoveragePriority.rank(rj).compareTo(CoveragePriority.rank(other))<0);
  var urls=TariffSourceMonitor.sources(c).stream().map(Object::toString).toList();
  check(urls.indexOf(sp.sourceUrl())<urls.indexOf(other.sourceUrl()));
  check(urls.indexOf(rj.sourceUrl())<urls.indexOf(other.sourceUrl()));
  check(urls.indexOf(mg.sourceUrl())<urls.indexOf(other.sourceUrl()));
  var seeds=TariffSourceMonitor.stateSeeds(c).stream().map(Object::toString).toList();
  check(seeds.indexOf("https://artemis.mg.gov.br/")<seeds.indexOf("https://www.agepar.pr.gov.br/Pagina/Rodovias"));
  var states=NationalCoverageAudit.inspect(c,LocalDate.of(2026,12,18)).primaryStates();
  check(states.stream().map(NationalCoverageAudit.StateCoverage::uf).toList().equals(List.of("SP","RJ","MG")));
  check(states.stream().allMatch(s->s.active()==1&&s.withGaps()==1));
  check(states.get(1).gapsUnknownRadius()==1);
  System.out.println("Prioridade SP/RJ/MG e auditoria aprovadas");
 }
}
