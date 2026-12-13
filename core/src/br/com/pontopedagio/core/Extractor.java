package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.regex.*;

/** Deterministic local parser. Candidates are not confirmed facts; no network or tariff lookup. */
public final class Extractor {
 private Extractor(){}
 public enum Field { COMPANY,CIA,ASSISTANCE,DATE,ACCEPTED,SCHEDULED,ETA,ASSISTED_VEHICLE,ASSISTED_PLATE,ORIGIN,DESTINATION,DESTINATION_TYPE }
 public enum Status { MISSING,EXTRACTED,INFERRED,CONFLICT,INVALID }
 public record Evidence(String value,int firstLine,int lastLine,String original) {}
 public record Candidate(Status status,List<Evidence> evidence) {
  public Candidate { evidence=List.copyOf(evidence); }
  public Optional<String> value(){return (status==Status.EXTRACTED||status==Status.INFERRED)?Optional.of(evidence.get(0).value()):Optional.empty();}
 }
 public record Appointment(String original,Map<Field,Candidate> fields) {
  public Appointment {fields=Map.copyOf(fields);}
  public Candidate field(Field f){return fields.getOrDefault(f,new Candidate(Status.MISSING,List.of()));}
 }
 private static final Pattern LABEL=Pattern.compile("(?iu)^\\s*(empresa|contratante|cia|ass(?:ist[eê]ncia)?s?|data(?: do atendimento)?|aceit[eo]|agendamento|pr[eé]via|ve[ií]culo(?: atendido)?|placa|origem|destino|tipo de destino|refer[eê]ncia|tel(?:efone)?|cpf(?:/cnpj)?|contato)\\s*:\\s*(.*)$");
 private static final Pattern SHORT_LABEL=Pattern.compile("(?iu)^\\s*(empresa|contratante|cia|ass(?:ist[eê]ncia)?s?|data(?: do atendimento)?|aceit[eo]|agendamento|pr[eé]via|ve[ií]culo(?: atendido)?|placa|origem|destino|tipo de destino|refer[eê]ncia|tel(?:efone)?|cpf(?:/cnpj)?|contato)\\s+(.+)$");
 private static Matcher labeled(String line){line=line.replaceFirst("^\\s*\\*{1,2}([^*]+)\\*{1,2}\\s*","$1 ");Matcher m=LABEL.matcher(line);return m.matches()?m:SHORT_LABEL.matcher(line);}
 private static Field label(String key){
  String k=java.text.Normalizer.normalize(key.toLowerCase(Locale.ROOT),java.text.Normalizer.Form.NFD).replaceAll("\\p{M}","");
  if(k.startsWith("ass"))return Field.ASSISTANCE;
  if(k.startsWith("data"))return Field.DATE;
  if(k.startsWith("veiculo"))return Field.ASSISTED_VEHICLE;
  return switch(k){case "empresa","contratante"->Field.COMPANY;case "cia"->Field.CIA;case "aceite","aceito"->Field.ACCEPTED;case "agendamento"->Field.SCHEDULED;case "previa"->Field.ETA;case "placa"->Field.ASSISTED_PLATE;case "origem"->Field.ORIGIN;case "destino"->Field.DESTINATION;case "tipo de destino"->Field.DESTINATION_TYPE;default->null;};
 }
 private static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);
 private static final DateTimeFormatter TIME=DateTimeFormatter.ofPattern("HH:mm[:ss]").withResolverStyle(ResolverStyle.STRICT);
 private static String normalize(Field field,String v){
  v=v.strip().replaceAll("\\s+"," ");
  try{
   if(field==Field.DATE)return LocalDate.parse(v,DATE).format(DATE);
   if(field==Field.ACCEPTED||field==Field.SCHEDULED)return LocalTime.parse(v,TIME).toString();
   if(field==Field.ASSISTED_PLATE){v=v.toUpperCase(Locale.ROOT).replaceAll("[ -]","");if(!v.matches("[A-Z0-9]{1,7}"))return "";}
  }catch(DateTimeException e){return "";}
  return v;
 }
 private static void add(Map<Field,List<Evidence>> out,Field f,String v,int first,int last,String raw){
  String val=normalize(f,v); out.computeIfAbsent(f,k->new ArrayList<>()).add(new Evidence(val,first,last,raw));
 }
 private static boolean destinationType(String line){return line.strip().matches("(?iu)^(resid[eê]ncia|oficina|ofc|concession[aá]ria)$");}
 private static boolean addressBoundary(String line){
  String v=line.strip(),plain=v.replace("*","").strip();
  return v.isEmpty()||destinationType(line)||labeled(line).matches()||v.startsWith("*")||plain.matches("(?iu)^(origem|destino|observa[cç][aã]o|segurado|atendimento)(?:\\s*:.*|\\s*)$")||plain.matches("(?iu)^(tel\\b|cpf\\b|contato\\b|ignore\\b|instru[cç][aã]o\\b|para\\s+(?:as|às)\\s+).*");
 }
 public static Appointment appointment(String original){
  Objects.requireNonNull(original);String[] lines=original.split("\\R",-1);Map<Field,List<Evidence>> found=new EnumMap<>(Field.class);
  for(int i=0;i<lines.length;i++){
   String header=lines[i].strip().replace("*","").strip();
   if(header.equalsIgnoreCase("ORIGEM")||header.equalsIgnoreCase("DESTINO")){
    int start=i;var value=new StringBuilder();
    while(i+1<lines.length&&!addressBoundary(lines[i+1])){if(value.length()>0)value.append(' ');value.append(lines[++i].strip());}
    if(value.length()>0)add(found,header.equalsIgnoreCase("ORIGEM")?Field.ORIGIN:Field.DESTINATION,value.toString(),start+1,i+1,String.join("\n",Arrays.copyOfRange(lines,start,i+1)));
    if(header.equalsIgnoreCase("DESTINO")&&value.length()>0&&i+1<lines.length&&destinationType(lines[i+1])){i++;add(found,Field.DESTINATION_TYPE,lines[i],i+1,i+1,lines[i]);}
    continue;
   }
   Matcher schedule=Pattern.compile("(?iu)^\\s*para\\s+(?:as|às)\\s+(\\d{2}:\\d{2})\\s*$").matcher(lines[i]);if(schedule.matches()){add(found,Field.SCHEDULED,schedule.group(1),i+1,i+1,lines[i]);continue;}
   Matcher m=labeled(lines[i]);if(!m.matches())continue;
   Field f=label(m.group(1));if(f==null)continue;
   int start=i;String val=m.group(2);
   if(f==Field.ORIGIN||f==Field.DESTINATION){
    while(i+1<lines.length&&!addressBoundary(lines[i+1])){
     val+=" "+lines[++i].strip();
    }
   }
   add(found,f,val,start+1,i+1,String.join("\n",Arrays.copyOfRange(lines,start,i+1)));
   if(f==Field.DESTINATION&&!val.isBlank()&&i+1<lines.length&&destinationType(lines[i+1])){i++;add(found,Field.DESTINATION_TYPE,lines[i],i+1,i+1,lines[i]);}
  }
  // Recognize the explicitly delimited PIER-style header; never guess the year.
  for(int i=0;i+5<lines.length;i++)if(lines[i].strip().equalsIgnoreCase("*ATENDIMENTO*")&&lines[i+1].strip().matches("[A-Za-z][A-Za-z .&-]{0,60}")&&lines[i+3].strip().matches("[0-9]{5,}/[0-9]+")&&lines[i+4].strip().matches("[0-9]{2}/[0-9]{2} [0-9]{2}:[0-9]{2}")&&lines[i+5].strip().matches("(?i)[0-9]+ min\\.?")){
   add(found,Field.COMPANY,lines[i+1],i+2,i+2,lines[i+1]);
   add(found,Field.ASSISTANCE,lines[i+3],i+4,i+4,lines[i+3]);
   add(found,Field.SCHEDULED,lines[i+4].strip().substring(6),i+5,i+5,lines[i+4]);
   add(found,Field.ETA,lines[i+5],i+6,i+6,lines[i+5]);
  }
  // First unlabeled line is a tentative company candidate if a CIA label exists anywhere.
  boolean inferredCompany=false;int first=0;while(first<lines.length&&lines[first].isBlank())first++;
  if(!found.containsKey(Field.COMPANY)&&first+1<lines.length&&!labeled(lines[first]).matches()&&lines[first].strip().matches("(?u)[\\p{L}][\\p{L} .&'-]{0,70}")){
   if(found.containsKey(Field.CIA)){add(found,Field.COMPANY,lines[first],first+1,first+1,lines[first]);inferredCompany=true;}
  }
  Map<Field,Candidate> result=new EnumMap<>(Field.class);
  for(Field f:Field.values()){List<Evidence> list=found.getOrDefault(f,List.of());long unique=list.stream().map(Evidence::value).distinct().count();result.put(f,new Candidate(unique==0?Status.MISSING:unique>1?Status.CONFLICT:list.get(0).value().isBlank()?Status.INVALID:(f==Field.COMPANY&&inferredCompany?Status.INFERRED:Status.EXTRACTED),list));}
  return new Appointment(original,result);
 }
 public enum Kind { PASSAGE,NON_TOLL,UNKNOWN }
 public record Transaction(String id,LocalDate received,LocalDateTime time,String vehicle,String plate,String description,long debitCents,Kind kind,int firstLine,int lastLine,String raw){}
 public record Statement(String original,List<Transaction> transactions,List<Integer> unresolvedLines){
  public Statement{transactions=List.copyOf(transactions);unresolvedLines=List.copyOf(unresolvedLines);}
 }
 private static final String D="(\\d{2}/\\d{2}/\\d{4})";
 private static final Pattern ROW=Pattern.compile("^\\s*"+D+"\\s+(?:"+D+"\\s+)?(\\d{2}:\\d{2}(?::\\d{2})?)\\s+(.+?)\\s+(-?(?:\\d{1,3}(?:\\.\\d{3})+|\\d+)[,.]\\d{1,2})\\s*$");
 private static final Pattern PLATE=Pattern.compile("(?i)^(.+?)\\s+(?:-\\s*)?([A-Z]{3}-?[0-9][A-Z0-9][0-9]{2})\\s+(.+)$");
 private static final Pattern START=Pattern.compile("^\\s*\\d{2}/\\d{2}/\\d{4}\\s+");
 private static long cents(String amount){String s=amount.contains(",")?amount.replace(".","").replace(',','.'):amount;return new BigDecimal(s).movePointRight(2).longValueExact();}
 private static Optional<Transaction> row(String id,String joined,String raw,int first,int last){
  Matcher m=ROW.matcher(joined);if(!m.matches())return Optional.empty();
  try{
   LocalDate firstDate=LocalDate.parse(m.group(1),DATE),d=m.group(2)==null?firstDate:LocalDate.parse(m.group(2),DATE);
   LocalDateTime dt=LocalDateTime.of(d,LocalTime.parse(m.group(3),TIME));
   Matcher p=PLATE.matcher(m.group(4));String vehicle="",plate="",desc=m.group(4);
   if(p.matches()){vehicle=p.group(1).strip().replaceFirst("\\s*-\\s*$","");plate=p.group(2).replace("-","").toUpperCase(Locale.ROOT);desc=p.group(3).strip();}
   String upper=desc.toUpperCase(Locale.ROOT);
   Kind kind=upper.matches(".*\\b(RECARGA|MENSALIDADE|ESTACIONAMENTO|ESTADIA|ESTORNO|CANCELAMENTO)\\b.*")?Kind.NON_TOLL:upper.matches(".*\\b(PASSAGEM|PEDÁGIO|PEDAGIO)\\b.*")?Kind.PASSAGE:Kind.UNKNOWN;
   long debit=cents(m.group(5));if(debit<0&&kind==Kind.PASSAGE)kind=Kind.UNKNOWN;
   return Optional.of(new Transaction(id,m.group(2)==null?null:firstDate,dt,vehicle,plate,desc,debit,kind,first,last,raw));
  }catch(RuntimeException e){return Optional.empty();}
 }
 public static Statement statement(String documentId,String original){
  if(documentId==null||documentId.isBlank())throw new IllegalArgumentException("ID obrigatório");
  Objects.requireNonNull(original);var layout=StatementLayout.discover(documentId,original);if(layout.isPresent())return layout.get();String[] lines=original.split("\\R",-1);List<Transaction> tx=new ArrayList<>();List<Integer> unresolved=new ArrayList<>();
  for(int i=0;i<lines.length;i++){
   if(!START.matcher(lines[i]).find())continue;
   int first=i;String joined=lines[i].strip();Optional<Transaction> parsed=row(documentId+":"+(first+1),joined,lines[i],first+1,i+1);
   while(parsed.isEmpty()&&i+1<lines.length&&i-first<12&&!START.matcher(lines[i+1]).find()){
    if(lines[i+1].isBlank()){i++;continue;}
    if(lines[i+1].matches("(?iu)^\\s*(data|veículo|tipo|descrição|valor)\\s*$"))break;
    joined+=" "+lines[++i].strip();parsed=row(documentId+":"+(first+1),joined,String.join("\n",Arrays.copyOfRange(lines,first,i+1)),first+1,i+1);
   }
   if(parsed.isPresent())tx.add(parsed.get());else unresolved.add(first+1);
  }
  return new Statement(original,tx,unresolved);
 }
}
