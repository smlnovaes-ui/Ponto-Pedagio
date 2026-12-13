package br.com.pontopedagio.core;
import java.util.*;
import java.time.*;
import java.time.format.*;
import java.math.BigDecimal;
import java.text.Normalizer;
/** Discovers a labelled layout from the document itself, never from personal values. */
final class StatementLayout {
 private StatementLayout(){}
 enum Field { DATE,TIME,DATETIME,RECEIVED,PLATE,VEHICLE,DESCRIPTION,AMOUNT }
 private static Field field(String raw){
  String s=Normalizer.normalize(raw.strip().toLowerCase(Locale.ROOT),Normalizer.Form.NFD).replaceAll("\\p{M}","").replaceAll("\\s+"," ");
  return switch(s){
   case "data da transacao","data da passagem","data de transacao" -> Field.DATE;
   case "hora da transacao","hora da passagem","horario da passagem","hora" -> Field.TIME;
   case "data/hora da transacao","data e hora da passagem","data e hora da transacao" -> Field.DATETIME;
   case "data de recebimento","data da cobranca" -> Field.RECEIVED;
   case "placa" -> Field.PLATE;
   case "veiculo","modelo" -> Field.VEHICLE;
   case "descricao","praca de pedagio","praca","local da passagem" -> Field.DESCRIPTION;
   case "valor debitado","valor da transacao","valor (r$)","valor" -> Field.AMOUNT;
   default -> null;
  };
 }
 private static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);
 private static final DateTimeFormatter TIME=DateTimeFormatter.ofPattern("HH:mm[:ss]").withResolverStyle(ResolverStyle.STRICT);
 static AdaptiveMemory.Pattern pattern(String original){
  for(String line:original.split("\\R",-1)){
   if(line.contains("\t")&&line.toLowerCase(Locale.ROOT).contains("valor"))return AdaptiveMemory.Pattern.STATEMENT_TAB;
   if(line.contains(";")&&line.toLowerCase(Locale.ROOT).contains("valor"))return AdaptiveMemory.Pattern.STATEMENT_SEMICOLON;
  }return AdaptiveMemory.Pattern.STATEMENT_LEGACY;
 }
 static Optional<Extractor.Statement> discover(String id,String original){
  String[] lines=original.split("\\R",-1);
  for(int h=0;h<Math.min(lines.length,30);h++){
   String delimiter=lines[h].contains("\t")?"\t":lines[h].contains(";")?";":null;
   if(delimiter==null)continue;
   String[] headers;try{headers=NationalPlazaCatalog.csv(lines[h],delimiter.charAt(0)).get(0).toArray(new String[0]);}catch(RuntimeException e){continue;}
   var positions=new EnumMap<Field,Integer>(Field.class);boolean duplicate=false;
   for(int i=0;i<headers.length;i++){Field f=field(headers[i]);if(f!=null&&positions.put(f,i)!=null)duplicate=true;}
   if(!positions.containsKey(Field.DESCRIPTION)||!positions.containsKey(Field.AMOUNT))continue;
   boolean separate=positions.containsKey(Field.DATE)&&positions.containsKey(Field.TIME);
   boolean combined=positions.containsKey(Field.DATETIME);
   if(duplicate||separate==combined||(combined&&(positions.containsKey(Field.DATE)||positions.containsKey(Field.TIME))))return Optional.of(new Extractor.Statement(original,List.of(),List.of(h+1)));
   var tx=new ArrayList<Extractor.Transaction>();var unresolved=new ArrayList<Integer>();
   for(int i=0;i<h;i++)if(lines[i].matches("^\\s*\\d{2}/\\d{2}/\\d{4}.*"))unresolved.add(i+1);
   for(int i=h+1;i<lines.length;i++){
    if(lines[i].isBlank()||lines[i].equals(lines[h]))continue;
    try{
     String[] cells=NationalPlazaCatalog.csv(lines[i],delimiter.charAt(0)).get(0).toArray(new String[0]);
     if(cells.length!=headers.length)throw new IllegalArgumentException();
     java.util.function.Function<Field,String> get=f->positions.containsKey(f)?cells[positions.get(f)].strip():"";
     String date=get.apply(Field.DATE),time=get.apply(Field.TIME);
     if(combined){String[] dt=get.apply(Field.DATETIME).split("\\s+");if(dt.length!=2)throw new IllegalArgumentException();date=dt[0];time=dt[1];}
     LocalDateTime when=LocalDateTime.of(LocalDate.parse(date,DATE),LocalTime.parse(time,TIME));
     String received=get.apply(Field.RECEIVED),plate=get.apply(Field.PLATE).replace("-","").toUpperCase(Locale.ROOT),description=get.apply(Field.DESCRIPTION),amount=get.apply(Field.AMOUNT).replaceFirst("^R\\$\\s*","");
     if(!plate.isEmpty()&&!plate.matches("[A-Z]{3}[0-9][A-Z0-9][0-9]{2}")||description.isEmpty()||!amount.matches("-?(?:\\d{1,3}(?:\\.\\d{3})+|\\d+)[,.]\\d{1,2}"))throw new IllegalArgumentException();
     long cents=new BigDecimal(amount.contains(",")?amount.replace(".","").replace(',','.'):amount).movePointRight(2).longValueExact();
     String upper=description.toUpperCase(Locale.ROOT);
     var kind=upper.matches(".*\\b(RECARGA|MENSALIDADE|ESTACIONAMENTO|ESTADIA|ESTORNO|CANCELAMENTO)\\b.*")?Extractor.Kind.NON_TOLL:upper.matches(".*\\b(PASSAGEM|PEDÁGIO|PEDAGIO)\\b.*")&&cents>=0?Extractor.Kind.PASSAGE:Extractor.Kind.UNKNOWN;
     tx.add(new Extractor.Transaction(id+":"+(i+1),received.isEmpty()?null:LocalDate.parse(received,DATE),when,get.apply(Field.VEHICLE),plate,description,cents,kind,i+1,i+1,lines[i]));
    }catch(RuntimeException invalid){unresolved.add(i+1);}
   }
   return Optional.of(new Extractor.Statement(original,tx,unresolved));
  }
  return Optional.empty();
 }
}
