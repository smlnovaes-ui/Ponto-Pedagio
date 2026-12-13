package br.com.pontopedagio.core;
import java.math.BigDecimal;import java.time.*;import java.util.*;import java.util.regex.*;
/** Candidate extraction from a labelled proportional tariff table. Never promotes a scraped row to reviewed evidence. */
public final class FreeFlowTable{
 private FreeFlowTable(){}
 public record Candidate(String road,String portal,int kmMeters,String scope,long fullCents,long tagCents,LocalDate from,LocalDate untilExclusive){}
 private static final Pattern TITLE=Pattern.compile("(?iu)SP[- ]?(\\d{3})\\s*[-–]\\s*(P\\d+[a-z]?)\\s*\\(Km\\s*(\\d{1,3})\\+(\\d{3})\\)\\s*[-–]\\s*(.+?)(?:\\s*[—–]\\s*\\w{3}/\\d{2})?$");
 private static final Pattern CAT=Pattern.compile("(?i)^\\s*1\\s*(?:[|;]\\s*|\\s+)CAT[- ]?1\\s*(?:[|;]\\s*|\\s+)\\d+[,]\\d{3,}\\s*(?:[|;]\\s*|\\s+)(\\d+[,]\\d{2})\\s*(?:[|;]\\s*|\\s+)(\\d+[,]\\d{2})\\s*\\|?\\s*$");
 public static List<Candidate> parse(String text,LocalDate from,LocalDate until){
  if(text==null||text.length()>500000||from==null||until==null||!until.isAfter(from))throw new IllegalArgumentException("Vigência ou documento inválido");
  var out=new ArrayList<Candidate>();String road="",portal="",scope="";int km=0;boolean labelled=false;
  for(String raw:text.split("\\R")){String line=raw.strip().replaceFirst("^#+\\s*","");var title=TITLE.matcher(line);if(title.matches()){road="SP-"+title.group(1);portal=title.group(2).toUpperCase(Locale.ROOT);km=Integer.parseInt(title.group(3))*1000+Integer.parseInt(title.group(4));scope=title.group(5).strip();labelled=false;continue;}
   String norm=NationalPlazaCatalog.norm(line);if(!road.isEmpty()&&norm.contains("tarifa")&&norm.contains("avi")&&(norm.contains("manual")||norm.contains("cheia"))){labelled=true;continue;}
   if(labelled){var m=CAT.matcher(line.replaceFirst("^\\|\\s*",""));if(m.matches()){long full=cents(m.group(1)),tag=cents(m.group(2));if(tag>full)throw new IllegalArgumentException("Tabela incoerente");out.add(new Candidate(road,portal,km,scope,full,tag,from,until));road="";labelled=false;}}
  }return List.copyOf(out);
 }
 private static long cents(String s){return new BigDecimal(s.replace(',','.')).movePointRight(2).longValueExact();}
}
