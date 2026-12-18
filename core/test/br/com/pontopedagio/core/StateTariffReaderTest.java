package br.com.pontopedagio.core;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.math.BigDecimal;
import java.util.*;

public final class StateTariffReaderTest {
 static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
 static final Instant NOW=Instant.parse("2026-12-18T12:00:00Z");
 static NationalTollCatalog.Toll toll(String concession,String type){
  return new NationalTollCatalog.Toll("p-"+type,"Caldas",concession,"BR-459","MG","Caldas",40550,
   "-22","-46","ARTEMIG","Ambos",type,"Ativa",Map.of("categoria_1",new BigDecimal("10.00")),
   LocalDate.parse("2025-01-01"),null,NationalTollCatalog.SourceKind.OFFICIAL_STATE,"https://artemig.mg.gov.br",NOW);
 }
 static final String TEXT="DELIBERAÇÃO ARTEMIG Nº 01. Concessionária Rodovias do Sul de Minas SPE S.A. DELIBERA: "+
  "Art. 5º - Alterar, em consequência, com efeitos econômico-financeiros a partir da data-base de reequilíbrio contratual de 09 de outubro de 2025, "+
  "a tarifa de pedágio para a categoria CAT 1, após arredondamento, para R$ 10,10.";
 static final URI PDF=URI.create("https://artemig.mg.gov.br/wp-content/uploads/2025/10/SEI_123932623_Deliberacao-01.pdf");
 static List<TariffRevisionLedger.Revision> parse(String text,NationalTollCatalog.Catalog cat){
  return StateTariffReader.parse(StateTariffReader.State.MG,PDF,text.getBytes(StandardCharsets.UTF_8),text,NOW,cat);
 }
 public static void main(String[] args){
  var cat=new NationalTollCatalog.Catalog(List.of(toll("EPR Sul de Minas","Praça física"),
   toll("EPR Sul de Minas","Free Flow"),toll("Outra","Praça física")),NOW,0,Set.of("MG"));
  var revisions=parse(TEXT,cat);
  check(revisions.size()==1&&revisions.get(0).price().equals(new BigDecimal("10.10"))&&
   revisions.get(0).from().equals(LocalDate.parse("2025-10-09")),"decisão explícita CAT 1");
  check(parse(TEXT+" A aplicação está suspensa a aplicação por decisão.",cat).isEmpty(),"suspensão");
  check(parse(TEXT.replace("categoria CAT 1","categoria CAT 2"),cat).isEmpty(),"categoria incorreta");
  check(parse(TEXT.replace("09 de outubro de 2025","31 de fevereiro de 2025"),cat).isEmpty(),"data inválida");
  check(StateTariffReader.parse(StateTariffReader.State.PR,PDF,new byte[]{1},TEXT,NOW,cat).isEmpty(),"UF divergente");
  check(!StateTariffReader.allowed(URI.create("https://artemig.mg.gov.br.evil.test/wp-content/uploads/a.pdf")),"host externo");
  String html="<div id='modal-legislacao-1631'><div class='modal-body'><p>Descrição: Reajuste tarifa Rota 116</p></div>"+
   "<a href='https://www.agetransp.rj.gov.br/atos-normativos/deliberacoes/numero/1631/download'>Baixar</a></div>";
  var d=StateTariffReader.discover(StateTariffReader.State.RJ,URI.create(StateTariffReader.State.RJ.indexes.get(2)),html);
  check(d.candidates().size()==1,"descoberta AGETRANSP");
  var pr=StateTariffReader.discover(StateTariffReader.State.PR,URI.create(StateTariffReader.State.PR.indexes.get(0)),
   "<a href='https://www.agepar.pr.gov.br/sites/default/files/tarifa.pdf'>Reajuste de pedágio</a>");
  check(pr.candidates().size()==1,"descoberta AGEPAR");
  var rjToll=new NationalTollCatalog.Toll("rj","P1","Rota 116","RJ-116","RJ","",10000,"","","AGETRANSP","Ambos",
   "Praça física","Ativa",Map.of("categoria_1",new BigDecimal("8.00")),LocalDate.parse("2024-01-01"),null,
   NationalTollCatalog.SourceKind.OFFICIAL_STATE,"https://www.agetransp.rj.gov.br",NOW);
  var rjCat=new NationalTollCatalog.Catalog(List.of(rjToll),NOW,0,Set.of("RJ"));
  String page="<h2>Tarifa máxima homologada para Rota 116</h2><table><tr><th>Veículo</th><th>Mult. tarifa</th></tr>"+
   "<tr><td>Automóvel</td><td>2 eixos</td><td>1</td><td>R$ 9,60</td></tr></table>"+
   "<p>Cobrança praticada a partir de 01/08/2025.</p><a href='https://www.agetransp.rj.gov.br/atos-normativos/deliberacoes/numero/1631/visualizar'>Ato</a>";
  var rj=StateTariffReader.parse(StateTariffReader.State.RJ,URI.create(StateTariffReader.State.RJ.indexes.get(0)),
   page.getBytes(StandardCharsets.UTF_8),page,NOW,rjCat);
  check(rj.size()==1&&rj.get(0).price().equals(new BigDecimal("9.60")),"tabela AGETRANSP");
  var conflict=new TariffRevisionLedger.Revision(rj.get(0).identity(),rj.get(0).from(),null,new BigDecimal("9.70"),
   rj.get(0).source(),rj.get(0).sha256(),NOW);
  var batch=StateTariffReader.consolidate(List.of(rj.get(0),conflict));
  check(batch.pending()&&batch.revisions().isEmpty(),"conflito exige revisão");
  System.out.println("Fontes estaduais e decisões tarifárias verificadas");
 }
}
