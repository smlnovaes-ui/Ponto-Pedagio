package br.com.pontopedagio.core;
import java.util.*;
import java.time.*;
import java.util.regex.*;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;

/** Local review: a confirmed selection is not geographic or tariff validation. */
public final class ImportReview {
 private ImportReview(){}
 public static Extractor.Statement parse(String text){
  try{
   byte[] hash=MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
   StringBuilder id=new StringBuilder("pedagio.import.");
   for(byte b:hash)id.append(String.format(Locale.ROOT,"%02x",b&255));
   return Extractor.statement(id.toString(),text);
  }catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}
 }
 private static Set<String> plates(String vehicle){
  var m=Pattern.compile("(?i)\\b[A-Z]{3}[- ]?[0-9][A-Z0-9][0-9]{2}\\b").matcher(vehicle);
  var out=new LinkedHashSet<String>();while(m.find())out.add(m.group().replaceAll("[- ]","").toUpperCase(Locale.ROOT));return out;
 }
 public static String plate(String vehicle){var found=plates(vehicle);return found.size()==1?found.iterator().next():"";}
 public static StatementReview.Review review(Extractor.Statement s,String appointmentId,String vehicle,LocalDate date,Map<String,String> assignments){
  return review(s,appointmentId,vehicle,date,null,assignments);
 }
 public static StatementReview.Review review(Extractor.Statement s,String appointmentId,String vehicle,LocalDate start,LocalDate end,Map<String,String> assignments){
  if(plates(vehicle).size()>1)throw new IllegalArgumentException("Mais de uma placa; confirme o veículo das passagens");
  return StatementReview.evaluate(s,new Association.Appointment(appointmentId,plate(vehicle),start==null?null:start.atStartOfDay(),end==null?null:end.atTime(LocalTime.MAX),Set.of()),Map.of(),assignments);
 }
 public static boolean duplicate(Extractor.Transaction a,Extractor.Transaction b){
  return AssociationLedger.fingerprint(a).equals(AssociationLedger.fingerprint(b));
 }
 public static List<StatementReview.Candidate> confirm(StatementReview.Review review,Set<String> ids){
  return confirm(review,ids,Set.of());
 }
 public static List<StatementReview.Candidate> confirm(StatementReview.Review review,Set<String> ids,Set<String> confirmedKinds){
  var selected=new ArrayList<StatementReview.Candidate>();
  for(var c:review.candidates())if(ids.contains(c.transaction().id())){
   var t=c.transaction();if(c.decision().status()==Association.Status.INCOMPATIVEL||t.debitCents()<0||t.kind()==Extractor.Kind.NON_TOLL||(t.kind()==Extractor.Kind.UNKNOWN&&!confirmedKinds.contains(t.id())))throw new IllegalStateException("Registro não elegível ou tipo não confirmado");
   selected.add(c);
  }
  if(selected.size()!=ids.size())throw new IllegalArgumentException("IDs desconhecidos");
  for(int i=0;i<selected.size();i++)for(int j=0;j<i;j++)if(duplicate(selected.get(i).transaction(),selected.get(j).transaction()))throw new IllegalStateException("Possível duplicidade: revise os registros antes de confirmar.");
  return List.copyOf(selected);
 }
}
