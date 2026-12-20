package br.com.pontopedagio.core;

import java.net.URI;
import java.time.*;
import java.math.BigDecimal;
import java.util.*;

public final class OfficialPlazaDiscoveryTest {
 static final URI GOV=URI.create("https://www.gov.br/antt/arquivo");
 static final LocalDate DAY=LocalDate.of(2026,12,20);
 static final Instant NOW=Instant.parse("2026-12-20T12:00:00Z");
 static void check(boolean value,String label){if(!value)throw new AssertionError(label);}
 static String table(String[] headers,String[] values){
  var h=new StringBuilder("<table><tr>");for(var s:headers)h.append("<th>").append(s).append("</th>");
  h.append("</tr><tr>");for(var s:values)h.append("<td>").append(s).append("</td>");return h.append("</tr></table>").toString();
 }
 static String location(){return table(new String[]{"Praça","Concessionária","Rodovia","UF","Município","Km","Latitude","Longitude","Sentido de cobrança","Tipo","Situação"},
  new String[]{"P05 Teste","Operadora","BR-999","SP","Cidade","2","-23.0000","-46.0100","Ambos os sentidos","Praça física","Ativa"});}
 static String fare(String price,String start){return table(new String[]{"Praça","Concessionária","Rodovia","UF","Km","Tarifa integral automóvel","Vigência inicial"},
  new String[]{"P05 Teste","Operadora","BR-999","SP","2",price,start});}
 static NationalTollCatalog.Catalog empty(){return new NationalTollCatalog.Catalog(List.of(),NOW,0,Set.of("SP"));}
 static OfficialPlazaDiscovery.Result result(String prices){
  return OfficialPlazaDiscovery.reconcile(ResearchTariffIntegrationTest.geometry(false),empty(),DAY,NOW,
   OfficialPlazaDiscovery.locations(GOV,location()),OfficialPlazaDiscovery.fares(GOV,prices,DAY,NOW),List.of());
 }
 public static void main(String[] args) throws Exception{
  var g=ResearchTariffIntegrationTest.geometry(false);
  var valid=result(fare("R$ 12,34","01/12/2026"));
  check(valid.proofs().size()==1&&valid.pending().isEmpty(),"prova completa");
  check(TollRouteSimulator.simulate(g,valid.catalog(),DAY).confirmedTotal().compareTo(new BigDecimal("12.34"))==0,"motor usa tarifa");
  check(OfficialPlazaDiscovery.locations(URI.create("https://example.com"),location()).isEmpty(),"fonte externa");
  check(result(fare("R$ 12,34","01/01/2027")).proofs().isEmpty(),"vigência futura");
  check(result(fare("R$ 12,34","01/12/2026")+fare("R$ 13,00","02/12/2026")).pending().size()==1,"conflito");
  check(result(fare("R$ 12,34","")).pending().size()==1,"sem vigência");
  check(OfficialPlazaDiscovery.locations(GOV,location().replace("Ativa","Inativa")).isEmpty(),"inativa");
  check(OfficialPlazaDiscovery.locations(GOV,location().replace("Ambos os sentidos","")).isEmpty(),"sem sentido");
  check(OfficialPlazaDiscovery.locations(GOV,location().replace("-46.0100","-47.0100")).size()==1,"local válido");
  var far=OfficialPlazaDiscovery.reconcile(g,empty(),DAY,NOW,OfficialPlazaDiscovery.locations(GOV,location().replace("-46.0100","-47.0100")),
   OfficialPlazaDiscovery.fares(GOV,fare("R$ 12,34","01/12/2026"),DAY,NOW),List.of());
  check(far.proofs().isEmpty()&&far.pending().isEmpty(),"fora da rota");
  var old=OfficialPlazaDiscovery.restore(g,empty(),DAY,NOW.plus(Duration.ofDays(31)),valid.proofs());
  check(old.catalog().tolls().get(0).verifiedTariff(1,DAY)==null,"cache antigo não cobra");
  var text=RouteTollPlanner.describeRoundTrip("A","B",g,g,valid.catalog(),valid.catalog(),DAY,null,
   FlowRouteOptions.empty(),FlowRouteOptions.empty(),List.of("Praça pendente"),List.of());
  check(!text.contains("Total calculado ida e volta")&&text.contains("Praça pendente"),"pendência bloqueia fechamento");
  var calls=new ArrayList<URI>();
  var found=OfficialPlazaDiscovery.discover(g,empty(),DAY,NOW,q->List.of(new JurisdictionDiscovery.Hit(GOV,"Ato")),u->{
   calls.add(u);return location()+fare("R$ 12,34","01/12/2026");});
  check(found.proofs().size()==1&&calls.stream().filter(GOV::equals).count()==1,"busca e deduplicação");
  var hits=OfficialPlazaDiscovery.governmentSearch("BR-999 pedágio",u->{
   check(u.getHost().equals("www.gov.br")&&u.getRawQuery().contains("SearchableText="),"busca pública");
   return "<a href='https://example.com'>Pedágio</a><a href='https://www.gov.br/antt/ato'>Tarifa BR-999</a>";
  });
  check(hits.size()==1&&hits.get(0).url().getPath().equals("/antt/ato"),"links oficiais da busca");
  String labelled="Praça: P05 Teste\nConcessionária: Operadora\nRodovia: BR-999\nUF: SP\nMunicípio: Cidade\nKm: 2\n"+
   "Latitude: -23.0000\nLongitude: -46.0100\nSentido de cobrança: Ambos os sentidos\nTipo: Praça física\nSituação: Ativa";
  check(OfficialPlazaDiscovery.locations(GOV,labelled).size()==1,"campos rotulados em texto PDF");
  var wrong=OfficialPlazaDiscovery.reconcile(g,empty(),DAY,NOW,OfficialPlazaDiscovery.locations(GOV,location()),
   OfficialPlazaDiscovery.fares(URI.create("https://www.artesp.sp.gov.br/ato"),fare("R$ 12,34","01/12/2026"),DAY,NOW),List.of());
  check(wrong.proofs().isEmpty()&&!wrong.pending().isEmpty(),"autoridade divergente");
  System.out.println("Descoberta e integração de praças validadas");
 }
}
