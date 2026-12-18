package br.com.pontopedagio.core;
import java.math.*;
import java.net.*;
import java.time.*;
import java.util.*;

public final class TariffRevisionLedgerTest {
 static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
 static NationalTollCatalog.Toll toll(){
  return new NationalTollCatalog.Toll("p6","Moreira César","Motiva RioSP","BR-116","SP","Pindamonhangaba",86900,
   "-22.93","-45.36","ANTT","Ambos","Praça física","Ativa",Map.of("categoria_1",new BigDecimal("17.10"),"categoria_2",new BigDecimal("34.20")),
   LocalDate.parse("2026-09-01"),null,NationalTollCatalog.SourceKind.OFFICIAL_ANTT,"https://www.gov.br/antt",Instant.parse("2026-12-17T12:00:00Z"));
 }
 static void rejects(Runnable r){try{r.run();throw new AssertionError("deveria rejeitar");}catch(IllegalArgumentException expected){}}
 public static void main(String[] args){
  var t=toll();var cat=new NationalTollCatalog.Catalog(List.of(t),Instant.EPOCH,0,Set.of("SP"));
  check(t.verifiedTariff(1,LocalDate.parse("2027-01-01")).equals(new BigDecimal("17.10")),"sem vencimento artificial");
  check(t.verifiedTariff(1,LocalDate.parse("2026-08-31"))==null,"antes do início");
  var root=URI.create(SourceDiscovery.DIRECTORY+"/ccr-rio-sp");
  var year=URI.create(root+"/revisoes-e-reajustes/2027");
  var doc=URI.create(year+"/decisao-123.pdf");
  var link=new SourceDiscovery.HistoryLink("Decisão 123",doc,null,true,year);
  var policy=new TariffRevisionLedger.Policy(root,Map.of(6,List.of(TariffRevisionLedger.Identity.of(t))));
  var act=new RegulatoryActReader.Result(doc,Instant.parse("2026-12-18T12:00:00Z"),"a".repeat(64),
   RegulatoryActReader.Status.CANDIDATE,LocalDate.parse("2027-01-01"),List.of(new RegulatoryActReader.Row(6,1800,"P6")),"teste");
  var revisions=TariffRevisionLedger.fromAct(policy,link,act,cat);
  check(revisions.size()==1,"ato vinculado");
  var saved=TariffRevisionLedger.decode(TariffRevisionLedger.encode(revisions));
  var resolved=TariffRevisionLedger.attach(cat,saved).tolls().get(0);
  check(resolved.verifiedTariff(1,LocalDate.parse("2026-12-31")).equals(new BigDecimal("17.10")),"histórico preservado");
  check(resolved.verifiedTariff(1,LocalDate.parse("2027-01-01")).equals(new BigDecimal("18.00")),"nova vigência");
  check(resolved.at(LocalDate.parse("2027-01-01")).sourceUrl().equals(doc.toString()),"origem da revisão");
  check(resolved.verifiedTariff(2,LocalDate.parse("2027-01-01"))==null,"não herdar categoria antiga");
  var wrong=new TariffRevisionLedger.Policy(URI.create(SourceDiscovery.DIRECTORY+"/via-cristais"),policy.plazas());
  check(TariffRevisionLedger.fromAct(wrong,link,act,cat).isEmpty(),"concessão diferente");
  var conflict=new TariffRevisionLedger.Revision(TariffRevisionLedger.Identity.of(t),LocalDate.parse("2027-01-01"),null,
    new BigDecimal("19.00"),doc,"b".repeat(64),Instant.parse("2026-12-18T12:00:00Z"));
  rejects(()->TariffRevisionLedger.merge(revisions,List.of(conflict)));
  var ended=new NationalTollCatalog.Toll(t.id(),t.name(),t.concession(),t.road(),t.uf(),t.municipality(),t.kmMeters(),
   t.latitude(),t.longitude(),t.regulator(),t.direction(),t.type(),t.status(),t.tariffs(),t.validFrom(),
   LocalDate.parse("2026-12-31"),t.sourceKind(),t.sourceUrl(),t.retrievedAt());
  check(ended.verifiedTariff(1,LocalDate.parse("2027-01-01"))==null,"fim expresso");
  var dynamic=new SourceDiscovery.Page(URI.create(root+"/revisoes-e-reajustes"),Instant.EPOCH,
   "<div class='tab-content' data-id='2027' data-url='"+year+"'></div>");
  check(SourceDiscovery.history(dynamic,Set.of(2027)).size()==1,"abas da ANTT");
  var listing=new SourceDiscovery.Page(year,Instant.EPOCH,"<a href='"+doc+"/view'>Decisão 123.pdf</a>");
  check(SourceDiscovery.history(listing,Set.of()).get(0).url().equals(doc),"PDF da página view");
  check(TariffSourceMonitor.compare("", "a".repeat(64))==TariffSourceMonitor.Change.BASELINE,"primeira coleta");
  check(TariffSourceMonitor.compare("a".repeat(64),"b".repeat(64))==TariffSourceMonitor.Change.CHANGED,"alteração");
  check(!TariffSourceMonitor.allowed(URI.create("https://127.0.0.1/")),"bloquear host externo");
  System.out.println("Vigência, revisões e fontes tarifárias aprovadas");
 }
}
