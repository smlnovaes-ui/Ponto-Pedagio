package br.com.pontopedagio.core;
import java.time.*;
import java.util.*;
/** Build report exclusively from the accepted audit snapshot. */
public final class Editor {
 private Editor(){}
 private static String field(Extractor.Appointment a,Extractor.Field f){return a.field(f).value().orElse("");}
 static ReportDocument.Header header(Intake i){
  var a=i.appointment();String accepted=field(a,Extractor.Field.ACCEPTED);if(accepted.isBlank())accepted=field(a,Extractor.Field.SCHEDULED);
  String vehicle=i.value(Nexus.Field.VEHICLE),plate=ImportReview.plate(vehicle);if(!plate.isBlank())vehicle=vehicle.replaceFirst("(?i)\\s*[-–—]?\\s*"+plate+"\\s*$","").strip();
  return new ReportDocument.Header(i.value(Nexus.Field.COMPANY),LocalDate.parse(i.value(Nexus.Field.DATE)),field(a,Extractor.Field.CIA),i.value(Nexus.Field.ASSISTANCE),accepted,field(a,Extractor.Field.ETA),field(a,Extractor.Field.ASSISTED_VEHICLE),field(a,Extractor.Field.ASSISTED_PLATE),vehicle,plate,i.value(Nexus.Field.ORIGIN),i.value(Nexus.Field.DESTINATION));
 }
 public static ReportDocument.Data data(Intake i,StatementAudit.Result audit){
  if(!audit.ready())throw new IllegalStateException("Auditoria pendente");
  var h=header(i);
  var gates=new HashMap<String,ReportGate.Row>();for(var row:audit.reportRows())gates.put(row.id(),row);
  var rows=new ArrayList<ReportDocument.Passage>();for(var line:audit.lines()){
   var p=line.geography().crossing().plaza();var from=line.evidence().stream().map(Pesquisador.Evidence::from).max(Comparator.naturalOrder()).orElseThrow();var until=line.evidence().stream().map(Pesquisador.Evidence::untilExclusive).min(Comparator.naturalOrder()).orElseThrow();
   String sources=String.join("; ",line.evidence().stream().map(Pesquisador.Evidence::url).collect(java.util.stream.Collectors.toList()));
   rows.add(new ReportDocument.Passage(gates.get(line.transaction().id()),line.transaction().time(),p.road(),String.format(Locale.forLanguageTag("pt-BR"),"%.3f",p.kmMeters()/1000.0),p.name()+" ("+p.municipality()+"/"+p.state()+")",sources,from,until));
  }
  return new ReportDocument.Data(h,rows);
 }
 public static String filename(ReportDocument.Header h){return "Controle_Pedagios_"+h.date()+"_"+safe(h.company())+"_"+safe(h.assistance())+".pdf";}
 private static String safe(String s){String n=s.replaceAll("[^\\p{L}\\p{N}_-]+","-").replaceAll("^-+|-+$","");return n.isBlank()?"Sem-identificacao":n.substring(0,Math.min(60,n.length()));}
}
