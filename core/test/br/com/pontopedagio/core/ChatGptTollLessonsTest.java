package br.com.pontopedagio.core;

import java.time.*;
import java.math.BigDecimal;
import java.util.*;

public class ChatGptTollLessonsTest {
 static void check(boolean value){if(!value)throw new AssertionError();}
 public static void main(String[] args){
  var empty=new NationalTollCatalog.Catalog(List.of(),Instant.EPOCH,0,Set.of("SP","RJ","MG"));
  var c=OfficialCnlFreeFlow.apply(empty);
  check(c.tolls().size()==9&&OfficialCnlFreeFlow.apply(c).tolls().size()==9);
  check(c.tolls().stream().filter(t->TollSemantics.kind(t)==TollSemantics.Kind.NON_CHARGE).count()==2);
  var mogi=c.tolls().stream().filter(t->t.id().equals("cnl-p02-n")).findFirst().orElseThrow();
  var conflict=ChatGptTollLessons.conflict(mogi).orElseThrow();
  check(conflict.regulator().equals(new BigDecimal("0.62"))&&conflict.operator().equals(new BigDecimal("0.60")));
  check(!FixedFreeFlowRules.hasFixedRule(mogi));
  var bertioga=c.tolls().stream().filter(t->t.id().equals("cnl-p03")).findFirst().orElseThrow();
  check(FixedFreeFlowRules.hasFixedRule(bertioga)&&bertioga.latitude().isEmpty());
  check(bertioga.verifiedTariff(1,LocalDate.of(2026,10,31))==null);
  check(bertioga.verifiedTariff(1,LocalDate.of(2026,11,1)).equals(new BigDecimal("7.27")));
  var blocked=OfficialCnlFreeFlow.invalidate(c,true);
  check(blocked.tolls().stream().noneMatch(FixedFreeFlowRules::hasFixedRule));
  check(blocked.tolls().stream().allMatch(t->t.verifiedTariff(1,LocalDate.of(2026,12,18))==null));
  check(TariffSourceMonitor.allowed(java.net.URI.create(ChatGptTollLessons.CNL_REGULATOR)));
  check(!ChatGptTollLessons.guidance("CARTOGRAFO").isBlank());
  System.out.println("Lições tarifárias e conflito CNL aprovados");
 }
}
