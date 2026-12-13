package br.com.pontopedagio.core;
import java.time.*;import java.util.*;
/** A temporal suggestion only. Never certifies selection or excludes a later confirmed passage. */
public final class TripWindow {
 private TripWindow(){}
 public record Suggestion(List<String> ids,boolean uncertain,String reason){public Suggestion{ids=List.copyOf(ids);}}
 public static Suggestion suggest(Extractor.Statement s,String vehicle,LocalDate day,LocalTime scheduled){
  String plate=ImportReview.plate(vehicle);
  if(plate.isBlank()||day==null||scheduled==null)return new Suggestion(List.of(),true,"Sem placa, data ou horário de referência");
  var anchor=day.atTime(scheduled);var earliest=anchor.minusMinutes(15);var latest=anchor.plusHours(18);
  var tx=s.transactions().stream().filter(t->t.kind()==Extractor.Kind.PASSAGE&&plate.equalsIgnoreCase(t.plate())&&!t.time().isBefore(earliest)&&!t.time().isAfter(latest)).sorted(Comparator.comparing(Extractor.Transaction::time)).toList();
  if(tx.isEmpty()||tx.get(0).time().isAfter(anchor.plusHours(3)))return new Suggestion(List.of(),true,"Nenhuma sequência próxima ao agendamento");
  var ids=new ArrayList<String>();LocalDateTime prev=null;
  for(var t:tx){if(prev!=null&&Duration.between(prev,t.time()).toMinutes()>180)break;ids.add(t.id());prev=t.time();}
  return new Suggestion(ids,true,"Hipótese temporal: confira outras viagens, paradas e retorno antes de confirmar");
 }
}
