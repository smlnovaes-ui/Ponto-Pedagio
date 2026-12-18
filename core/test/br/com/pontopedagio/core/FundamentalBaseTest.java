package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.net.URI;
import java.time.*;
import java.util.*;

public class FundamentalBaseTest {
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 static void rejects(Runnable r){try{r.run();throw new AssertionError("Aceitou prova inválida");}catch(IllegalArgumentException expected){}}
 static final LocalDate DAY=LocalDate.of(2026,12,18);
 static final String SOURCE="https://do-api-web-search.doe.sp.gov.br/v2/publications/754262b2-18ad-4435-c322-08df2e3e9a56";
 static final String PROOF="https://github.com/smlnovaes-ui/Ponto-Pedagio/blob/"+"a".repeat(40)+"/docs/fixture.txt";
 static NationalTollCatalog.Toll toll(String id,String uf,String url,BigDecimal value){
  return new NationalTollCatalog.Toll(id,"Praça Teste","Exemplo","SP-123",uf,"Teste",123000,"-23.12345","-46.12345",
   "ARTESP","Ambos","Praça física","Ativa",Map.of("categoria_1",value),DAY.minusDays(10),null,
   NationalTollCatalog.SourceKind.OFFICIAL_STATE,url,Instant.parse("2026-12-17T12:00:00Z"));
 }
 static NationalTollCatalog.Catalog catalog(NationalTollCatalog.Toll... t){
  return new NationalTollCatalog.Catalog(List.of(t),Instant.EPOCH,0,Set.of("SP","RJ","MG"));
 }
 static FundamentalProofLedger.Proof proof(FundamentalBase.Dimension d,NationalTollCatalog.Toll t){
  return new FundamentalProofLedger.Proof(d,t.id(),FundamentalProofLedger.fingerprint(t,DAY),DAY.minusDays(1),DAY.plusDays(1),
   "produtor","revisor",URI.create(PROOF),"b".repeat(64),"fixture-1");
 }
 static FundamentalBase.Row row(NationalTollCatalog.Toll t,List<FundamentalProofLedger.Proof> p){
  return FundamentalBase.inspect(catalog(t),DAY,null,p).rows().get(0);
 }
 public static void main(String[] args){
  var t=toll("fixture","SP",SOURCE,new BigDecimal("12.30"));
  var basic=row(t,List.of());
  check(!basic.complete()&&basic.facts().get(FundamentalBase.Dimension.GEOGRAPHY).state()==FundamentalBase.State.INCOMPLETE);
  check(basic.facts().get(FundamentalBase.Dimension.REGULATION).state()==FundamentalBase.State.VERIFIED);
  check(basic.facts().get(FundamentalBase.Dimension.TARIFF).state()==FundamentalBase.State.VERIFIED);
  var proofs=List.of(proof(FundamentalBase.Dimension.GEOGRAPHY,t),proof(FundamentalBase.Dimension.ROAD,t),
   proof(FundamentalBase.Dimension.AUDIT,t),proof(FundamentalBase.Dimension.TESTS,t));
  check(row(t,proofs).complete());
  var changed=toll("fixture","SP",SOURCE,new BigDecimal("12.31"));
  check(!row(changed,proofs).complete());
  check(FundamentalProofLedger.find(proofs,FundamentalBase.Dimension.TESTS,t,DAY.plusDays(2)).isEmpty());
  check(FundamentalProofLedger.find(List.of(proofs.get(0),proofs.get(0)),FundamentalBase.Dimension.GEOGRAPHY,t,DAY).isEmpty());
  var wrong=toll("wrong","SP","https://www.agetransp.rj.gov.br/operadoras/vialagos",new BigDecimal("12.30"));
  check(row(wrong,List.of()).facts().get(FundamentalBase.Dimension.REGULATION).state()!=FundamentalBase.State.VERIFIED);
  var untrusted=toll("untrusted","SP","https://example.com/tarifa",new BigDecimal("12.30"));
  check(row(untrusted,List.of()).facts().get(FundamentalBase.Dimension.TARIFF).state()!=FundamentalBase.State.VERIFIED);
  var duplicate=FundamentalBase.inspect(catalog(t,t),DAY,null,proofs);
  check(duplicate.rows().stream().allMatch(r->r.facts().get(FundamentalBase.Dimension.AUDIT).state()==FundamentalBase.State.MISSING));
  check(FundamentalBase.researchGaps(basic).contains("BASE_GEOGRAPHY"));
  check(!FundamentalBase.researchGaps(basic).contains("BASE_TESTS"));
  check(FundamentalProofLedger.parse(FundamentalProofLedger.HEADER+"\n").isEmpty());
  rejects(()->FundamentalProofLedger.parse("bad"));
  rejects(()->new FundamentalProofLedger.Proof(FundamentalBase.Dimension.AUDIT,"x","a".repeat(64),DAY,DAY,
   "same","same",URI.create(PROOF),"b".repeat(64),"case"));
  rejects(()->new FundamentalProofLedger.Proof(FundamentalBase.Dimension.AUDIT,"x","a".repeat(64),DAY,DAY,
   "one","two",URI.create("https://github.com/smlnovaes-ui/Ponto-Pedagio/blob/main/docs/test"),"b".repeat(64),"case"));
  check(FundamentalBase.inspect(catalog(t,toll("other","PR",SOURCE,BigDecimal.ONE)),DAY,null).rows().size()==1);
  check(ReferenceCases.CASES.size()==7);
  check(TollResearchTraining.tasks(catalog(t),DAY,null,List.of()).stream().anyMatch(task->task.gaps().contains("BASE_GEOGRAPHY")));
  System.out.println("Base fundamental · contrato, provas, vigência, duplicidades e pesquisa aprovados");
 }
}
