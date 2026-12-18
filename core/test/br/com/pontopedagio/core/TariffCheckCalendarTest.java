package br.com.pontopedagio.core;
import java.time.*;
public final class TariffCheckCalendarTest {
 public static void main(String[] args){
  check("2026-12-31T23:59:00Z","2027-01-01T06:00:00Z");
  check("2027-01-01T02:00:00Z","2027-01-01T06:00:00Z");
  check("2028-02-29T12:00:00Z","2028-03-01T06:00:00Z");
  check("2026-06-01T05:59:59Z","2026-06-01T06:00:00Z");
  check("2026-06-01T06:00:00Z","2026-07-01T06:00:00Z");
  System.out.println("Agendamento mensal e fuso horário aprovados");
 }
 static void check(String now,String expected){
  var actual=TariffCheckCalendar.next(Instant.parse(now)).toInstant();
  if(!actual.equals(Instant.parse(expected)))throw new AssertionError(actual+" != "+expected);
 }
}
