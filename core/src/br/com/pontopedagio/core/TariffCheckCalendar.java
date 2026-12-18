package br.com.pontopedagio.core;

import java.time.*;

/** Calendar schedule for the tariff check in Brazil. */
public final class TariffCheckCalendar {
 public static final ZoneId ZONE=ZoneId.of("America/Sao_Paulo");
 private TariffCheckCalendar(){}
 public static ZonedDateTime next(Instant now){
  var local=now.atZone(ZONE);
  var candidate=local.toLocalDate().withDayOfMonth(1).atTime(3,0).atZone(ZONE);
  return candidate.toInstant().isAfter(now)?candidate:candidate.plusMonths(1);
 }
}
