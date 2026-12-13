package br.com.pontopedagio.core;

import java.time.LocalDate;
import java.time.format.*;
import java.util.*;
import java.util.regex.*;

/** Conservative extraction; a hint is never confirmation. Original message remains unchanged. */
public final class AppointmentHints {
 private AppointmentHints(){}
 private static final Pattern DATE=Pattern.compile("(?im)^\\s*data(?:\\s+do\\s+atendimento)?\\s*:\\s*(\\d{2}/\\d{2}/\\d{4})\\s*$");
 public static Optional<String> date(String message){
  Set<String> dates=new HashSet<>();Matcher m=DATE.matcher(message);
  while(m.find()){String v=m.group(1);try{LocalDate.parse(v,DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT));dates.add(v);}catch(DateTimeParseException ignored){return Optional.empty();}}
  return dates.size()==1?Optional.of(dates.iterator().next()):Optional.empty();
 }
}
