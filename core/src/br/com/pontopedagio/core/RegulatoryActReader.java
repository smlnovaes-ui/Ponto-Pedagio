package br.com.pontopedagio.core;
import java.time.*;
import java.util.*;
import java.util.regex.*;
import java.text.Normalizer;
import java.security.MessageDigest;
import java.net.URI;
/** Conservative extraction: never turns an act into reviewed tariff evidence. */
public final class RegulatoryActReader {
 private RegulatoryActReader(){}
 public enum Status { CANDIDATE, PENDING, CONFLICT }
 public record Row(int plazaNumber,long cents,String raw){}
 public record Result(URI source,Instant fetchedAt,String hash,Status status,LocalDate effective,List<Row> rows,String reason){public Result{rows=List.copyOf(rows);}}
 private static final String MONTHS="janeiro fevereiro marco abril maio junho julho agosto setembro outubro novembro dezembro";
 private static final String DATE="(\\d{1,2})(?:[º°o])?\\s+de\\s+("+MONTHS.replace(" ","|")+")\\s+de\\s+(\\d{4})";
 private static final String EFFECT_PREFIX="(?:a partir (?:da|de)|(?:entra(?:ra|m)?|entrarao) em vigor (?:a|as|à|às)?|(?:sera|serao) (?:cobrada|cobradas|cobrado|cobrados|implementada|implementadas|implementado|implementados) (?:a partir (?:da|de)|a|as))\\s+(?:zero hora(?:s)?(?: do dia| de)?|0{1,2}:00(?: do dia| de)?)\\s+";
 private static final Pattern EFFECT=Pattern.compile(EFFECT_PREFIX+DATE);
 private static final Pattern NUMERIC_EFFECT=Pattern.compile(EFFECT_PREFIX+"(\\d{2})/(\\d{2})/(\\d{4})(?!\\d)");
 private static final Pattern ROW=Pattern.compile("(?im)^\\s*P(?:RACA\\s*)?0*(\\d{1,3})\\s*[|;]\\s*(?:R\\$\\s*)?(\\d{1,5}),(\\d{2})\\s*$");
 static String normalized(String s){return Normalizer.normalize(s,Normalizer.Form.NFD).replaceAll("\\p{M}","").toLowerCase(Locale.ROOT);}
 public static Result parse(SourceDiscovery.HistoryLink link,Instant fetchedAt,byte[] original,String text){
  if(!SourceDiscovery.historyDocumentLink(link)||original.length==0||original.length>8_000_000||text.length()>500_000)throw new IllegalArgumentException("Documento inválido");
  String hash;try{byte[] digest=MessageDigest.getInstance("SHA-256").digest(original);var b=new StringBuilder();for(byte v:digest)b.append(String.format(Locale.ROOT,"%02x",v&255));hash=b.toString();}catch(Exception e){throw new IllegalStateException(e);}
  String n=normalized(text);String flat=n.replaceAll("\\s+"," ");
  var dates=new TreeSet<LocalDate>();boolean invalid=false;
  var m=EFFECT.matcher(flat);while(m.find()){String context=flat.substring(Math.max(0,m.start()-220),m.start());if(!context.matches("(?s).*(tarifa|pedagio|novos valores|cobranca).*"))continue;try{dates.add(LocalDate.of(Integer.parseInt(m.group(3)),Arrays.asList(MONTHS.split(" ")).indexOf(m.group(2))+1,Integer.parseInt(m.group(1))));}catch(DateTimeException e){invalid=true;}}
  var numeric=NUMERIC_EFFECT.matcher(flat);while(numeric.find()){String context=flat.substring(Math.max(0,numeric.start()-220),numeric.start());String after=flat.substring(numeric.end(),Math.min(flat.length(),numeric.end()+180));if(!context.matches("(?s).*(tarifa|pedagio|novos valores|cobranca).*")&&!after.matches("(?s).*(novos valores|tarifa|pedagio).*"))continue;try{dates.add(LocalDate.of(Integer.parseInt(numeric.group(3)),Integer.parseInt(numeric.group(2)),Integer.parseInt(numeric.group(1))));}catch(DateTimeException e){invalid=true;}}
  var rows=new ArrayList<Row>();var numbers=new HashSet<Integer>();boolean duplicate=false;boolean category=false;
  // PDF text often preserves column spacing instead of HTML separators. Accept
  // only a labelled category-one table and exactly one price per plaza.
  var pdfRow=Pattern.compile("^p(?:raca)?\\s*0*([1-9][0-9]{0,2})\\s{2,}(?:r\\$\\s*)?([0-9]{1,5}),([0-9]{2})$");
  for(String line:n.split("\\R")){
   String l=line.strip();
   if(l.matches("(?:categoria 1|automoveis)\\s*[|;]\\s*(?:tarifa integral|tarifa de pedagio)(?:\\s*\\(r\\$\\))?")||
      l.matches("praca(?:\\s+n[º°o.]?)?\\s{2,}(?:categoria 1|automoveis)\\s{2,}tarifa integral\\s*\\(r\\$\\)")){
    category=true;continue;
   }
   if(l.isBlank())continue;
   if(category){
    var r=ROW.matcher(l);var pdf=pdfRow.matcher(l);
    int plaza;long cents;
    if(r.matches()){plaza=Integer.parseInt(r.group(1));cents=Long.parseLong(r.group(2))*100+Long.parseLong(r.group(3));}
    else if(pdf.matches()){plaza=Integer.parseInt(pdf.group(1));cents=Long.parseLong(pdf.group(2))*100+Long.parseLong(pdf.group(3));}
    else {category=false;continue;}
    if(plaza==0||!numbers.add(plaza))duplicate=true;
    rows.add(new Row(plaza,cents,line));
   }
  }
  List<Integer> header=null;boolean annex=false;
  for(String line:n.split("\\R")){
   String l=line.strip();
   if(l.equals("anexo")||l.equals("tabela de tarifas")){annex=true;header=null;continue;}
   if(!annex)continue;
   if(l.matches("(?:p(?:raca)?\\s*0*[1-9][0-9]{0,2}\\s*)+")){
    header=new ArrayList<>();var h=Pattern.compile("p(?:raca)?\\s*0*([1-9][0-9]{0,2})").matcher(l);while(h.find())header.add(Integer.parseInt(h.group(1)));continue;
   }
   if(header==null)continue;
   var row=Pattern.compile("^1\\s+automovel,?\\s+caminhonete\\s+e\\s+furgao\\s+2\\s+simples\\s+1(?:,0)?\\s+((?:[0-9]{1,5},[0-9]{2}\\s*)+)$").matcher(l);
   if(row.matches()){
    String[] amounts=row.group(1).strip().split("\\s+");
    if(amounts.length!=header.size()){duplicate=true;header=null;continue;}
    for(int k=0;k<amounts.length;k++){int plaza=header.get(k);if(!numbers.add(plaza))duplicate=true;rows.add(new Row(plaza,new java.math.BigDecimal(amounts[k].replace(',','.')).movePointRight(2).longValueExact(),line));}
    header=null;
   }
  }
  boolean ambiguous=flat.matches("(?s).*(?:terceiro dia subsequente|apos a publicacao|a partir da publicacao|retific[a-z]+|revog[a-z]+).*")||flat.matches("(?s).*(?:a partir d[aes]+|as)\\s+(?:[1-9]|0[1-9]|1[0-9]|2[0-3])\\s*(?:h|horas|:[0-5][0-9]).*");
  Status status=dates.size()>1||duplicate?Status.CONFLICT:dates.size()==1&&!invalid&&!ambiguous?Status.CANDIDATE:Status.PENDING;
  return new Result(link.url(),fetchedAt,hash,status,status==Status.CANDIDATE?dates.first():null,rows,status==Status.CANDIDATE?"Vigência candidata; identidade, abrangência e segunda fonte pendentes":status==Status.CONFLICT?"Datas ou praças conflitantes":"Vigência explícita inequívoca não identificada");
 }
}
