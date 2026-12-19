package br.com.pontopedagio.core;
import java.io.*;
import java.net.URI;
import java.time.*;
import java.util.*;
import java.math.BigDecimal;

public final class RouteSourceResearchTest {
 static final Instant NOW=Instant.parse("2026-12-19T12:00:00Z");
 static void check(boolean value,String msg){if(!value)throw new AssertionError(msg);}
 static NationalTollCatalog.Toll toll(String name,String uf,String regulator){
  return new NationalTollCatalog.Toll(name,"P6",name,"BR-116",uf,"Cidade",10000,
   "-22.0000","-46.0000",regulator,"Ambos","Praça física","Ativa",
   Map.of("categoria_1",new BigDecimal("17.10")),LocalDate.of(2026,1,1),null,
   NationalTollCatalog.SourceKind.AUXILIARY,"",NOW);
 }
 static StatementInvestigation.Provider provider(boolean down){
  return new StatementInvestigation.Provider(){
   public NationalPlazaCatalog.Catalog catalog(){throw new AssertionError("não solicitado");}
   public SourceDiscovery.Page directory()throws IOException{
    if(down)throw new IOException("indisponível");
    return new SourceDiscovery.Page(URI.create(SourceDiscovery.DIRECTORY),NOW,
      "<a href='ccr-rio-sp'>CCR Rio SP</a><a href='outra'>Outra</a>");
   }
   public SourceDiscovery.Page concession(SourceDiscovery.Link l){
    return new SourceDiscovery.Page(l.url(),NOW,"<a href='tarifas-de-pedagio'>Tarifas de Pedágio</a>");
   }
  };
 }
 static String table(){
  return "<table><tr><th>P1</th></tr><tr><td>1</td><td>Automóvel</td><td>2</td><td>Simples</td><td>1</td><td>17,10</td></tr></table>";
 }
 public static void main(String[] args){
  var federal=toll("RioSP","SP","ANTT");var state=toll("Rota 116","RJ","AGETRANSP");
  check(RouteSourceResearch.jurisdiction(federal)==RouteSourceResearch.Jurisdiction.FEDERAL,"federal em SP");
  check(RouteSourceResearch.jurisdiction(state)==RouteSourceResearch.Jurisdiction.STATE,"estadual em RJ");
  var calls=new ArrayList<URI>();var operators=new ArrayList<OfficialSources.Source>();
  TariffInvestigation.Provider tariffs=l->new SourceDiscovery.Page(l.url(),NOW,table());
  StateResearch.Transport states=u->{calls.add(u);return "<h1>Tarifa máxima homologada para Rota 116</h1>";};
  RouteSourceResearch.OperatorTransport ops=s->{operators.add(s);return new OfficialSources.Retrieved(s,NOW,"Página");};
  var result=RouteSourceResearch.investigate(List.of(federal,state),provider(true),tariffs,states,ops);
  check(result.federal().size()==1&&result.federal().get(0).status()==StatementInvestigation.Status.UNAVAILABLE,"falha preservada");
  check(result.tariffs().size()==1&&result.tariffs().get(0).candidates().size()==1,"alternativa oficial lida");
  check(result.tariffs().get(0).link().url().toString().contains("ccr-rio-sp"),"concessão correta");
  check(!calls.isEmpty()&&calls.stream().allMatch(u->u.getHost().contains("agetransp")),"busca estadual restrita");
  check(operators.equals(List.of(OfficialSources.Source.MOTIVA_RIOSP)),"concessionária correta");
  calls.clear();operators.clear();
  result=RouteSourceResearch.investigate(List.of(state),provider(true),tariffs,states,ops);
  check(result.federal().isEmpty()&&result.tariffs().isEmpty()&&operators.isEmpty(),"sem ANTT para estadual");
  calls.clear();
  result=RouteSourceResearch.investigate(List.of(federal),provider(false),tariffs,states,ops);
  check(calls.isEmpty()&&!result.tariffs().isEmpty(),"sem consulta estadual para federal");
  var unknown=toll("Outra","SP","");
  check(RouteSourceResearch.jurisdiction(unknown)==RouteSourceResearch.Jurisdiction.UNKNOWN,"jurisdição desconhecida");
  result=RouteSourceResearch.investigate(List.of(unknown),provider(false),tariffs,states,ops);
  check(!result.state().isEmpty()&&!result.federal().isEmpty(),"desconhecido gera pistas em ambas");
  result=RouteSourceResearch.investigate(List.of(federal),provider(true),l->{throw new IOException("fora do ar");},states,
   s->{throw new IOException("fora do ar");});
  check(result.tariffs().stream().allMatch(f->f.candidates().isEmpty()),"falha sem tarifa inventada");
  check(result.operators().get(0).status().contains("indisponível"),"falha da concessionária informada");
  check(RouteSourceResearch.federalFallback("Outra").isEmpty(),"sem URL presumida");
  check(RouteSourceResearch.federalFallback("Ecovias Rio Minas").size()==1,"alternativa Rio Minas");
  var fixture=RouteTariffConferenceTest.toll("middle",2000,"-46.0100","7.00","Praça física");
  var catalog=new NationalTollCatalog.Catalog(List.of(fixture),NOW,0,Set.of("SP"));
  var engine=RouteInvestigation.investigateEngine(RouteTariffConferenceTest.geometry(false),
   RouteTariffConferenceTest.geometry(true),LocalDate.of(2026,12,17),catalog,provider(true),tariffs,states,ops);
  check(engine.conference().legs().size()==2&&engine.research().legs().size()==2,"ida e volta pelo motor");
  check(!engine.sourceResearch().state().isEmpty(),"fontes estaduais chegam ao resultado do motor");
  check(engine.conference().legs().stream().allMatch(l->l.rows().stream().noneMatch(
   r->r.status()==RouteTariffConference.Status.CROSS_CHECKED)),"consulta não aprova tarifa");
  System.out.println("Pesquisa por jurisdição e fontes alternativas verificada");
 }
}
