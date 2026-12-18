package br.com.pontopedagio.core;

import java.net.URI;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

public final class StateTariffControlsTest {
 static final Instant NOW=Instant.parse("2026-12-18T12:00:00Z");
 static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
 static final BigDecimal WD=new BigDecimal("18.40"),HD=new BigDecimal("30.60");
 public static void main(String[] args){
  String notice="EPR Sul de Minas. Foram notificadas, em 7 de outubro de 2026, sobre a suspensão dos efeitos da Deliberação Artemig nº 41/2026.";
  var hold=StateTariffControls.parse("MG",StateTariffControls.MG_NOTICE,notice,NOW).orElseThrow();
  check(hold.from().equals(LocalDate.parse("2026-10-07"))&&hold.act()==41,"data e ato suspenso");
  check(StateTariffControls.decode(StateTariffControls.encode(hold)).equals(hold),"persistência");
  check(StateTariffControls.parse("MG",URI.create("https://evil.test/noticias/a/"),notice,NOW).isEmpty(),"fonte externa");
  check(StateTariffControls.parse("MG",StateTariffControls.MG_NOTICE,"EPR Sul de Minas anunciou reajuste.",NOW).isEmpty(),"sem suspensão");
  var release=StateTariffControls.release("MG",StateTariffControls.MG_NOTICE,
   "EPR Sul de Minas. Restabelece os efeitos da Deliberação Artemig nº 41/2026 a partir de 1 de dezembro de 2026.",NOW).orElseThrow();
  check(StateTariffControls.decodeRelease(StateTariffControls.encodeRelease(release)).equals(release),"persistência da liberação");
  var closed=StateTariffControls.close(hold,release);
  check(closed.through().equals(LocalDate.parse("2026-11-30")),"fim da suspensão");
  var t=StateTariffReaderTest.toll("EPR Sul de Minas","Praça física");
  var catalog=new NationalTollCatalog.Catalog(List.of(t),NOW,0,Set.of("MG"));
  var blocked=StateTariffControls.apply(catalog,List.of(closed)).tolls().get(0);
  check(blocked.verifiedTariff(1,LocalDate.parse("2026-10-06"))!=null,"histórico preservado");
  check(blocked.verifiedTariff(1,LocalDate.parse("2026-10-09"))==null,"suspensão bloqueia tarifa");
  check(blocked.verifiedTariff(1,LocalDate.parse("2026-12-01"))!=null,"liberação explícita");
  check(StateTariffCalendar.price(LocalDate.parse("2026-12-18"),WD,HD).equals(WD),"dia útil");
  check(StateTariffCalendar.price(LocalDate.parse("2026-12-19"),WD,HD).equals(HD),"sábado");
  check(StateTariffCalendar.price(LocalDate.parse("2026-04-23"),WD,HD).equals(HD),"feriado RJ");
  check(StateTariffCalendar.price(LocalDate.parse("2026-04-03"),WD,HD).equals(HD),"sexta-feira santa");
  check(StateTariffCalendar.price(LocalDate.parse("2026-12-08"),WD,HD)==null,"feriado municipal pendente");
  var lagosCatalog=OfficialStateTollLocations.apply(catalog);
  var lagos=lagosCatalog.tolls().stream().filter(x->x.id().equals("state-vialagos-rj124-22")).findFirst().orElseThrow();
  check(lagos.verifiedTariff(1,LocalDate.parse("2026-12-18")).equals(WD),"referência oficial em dia útil");
  check(lagos.verifiedTariff(1,LocalDate.parse("2026-12-19")).equals(HD),"referência oficial em sábado");
  check(lagos.verifiedTariff(1,LocalDate.parse("2025-07-31"))==null,"vigência anterior não inventada");
  String html="<h2>Tarifa máxima homologada para CCR Via Lagos</h2><table><tr><th>Veículo</th><th>eixos</th><th>mult. tarifa</th><th>Dias úteis</th><th>Sáb. Dom. e feriados</th></tr>"+
   "<tr><td>Automóvel, Caminhonete e Furgão</td><td>2 eixos simples</td><td>1</td><td>R$ 18,40</td><td>R$ 30,60</td></tr></table>"+
   "<p>Cobrança praticada a partir de 01/08/2025</p><a href='/atos-normativos/deliberacoes/numero/1630/visualizar'>Ato</a>";
  var revisions=StateTariffReader.parse(StateTariffReader.State.RJ,URI.create("https://www.agetransp.rj.gov.br/operadoras/vialagos"),
   html.getBytes(java.nio.charset.StandardCharsets.UTF_8),html,NOW,lagosCatalog);
  check(revisions.size()==1&&revisions.get(0).holidayPrice().equals(HD),"tabela oficial Via Lagos");
  var decoded=TariffRevisionLedger.decode(TariffRevisionLedger.encode(revisions));
  check(decoded.get(0).holidayPrice().equals(HD),"histórico com calendário");
  var resolved=TariffRevisionLedger.attach(new NationalTollCatalog.Catalog(List.of(lagos),NOW,0,Set.of("RJ")),decoded).tolls().get(0);
  check(resolved.verifiedTariff(1,LocalDate.parse("2026-12-19")).equals(HD),"tarifa de fim de semana");
  check(resolved.verifiedTariff(1,LocalDate.parse("2026-12-18")).equals(WD),"tarifa de dia útil");
  check(resolved.verifiedTariff(1,LocalDate.parse("2026-12-08"))==null,"calendário inconclusivo");
  System.out.println("Suspensões estaduais, restabelecimento e calendário Via Lagos aprovados");
 }
}
