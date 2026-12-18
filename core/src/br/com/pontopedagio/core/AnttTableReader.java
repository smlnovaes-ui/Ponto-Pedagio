package br.com.pontopedagio.core;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.regex.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Narrow HTML adapter for ANTT category 1 tables. All results are unreviewed candidates.
 * Never infers effective dates from publication dates or converts a candidate to Evidence. */
public final class AnttTableReader {
 private AnttTableReader(){}
 private static final Pattern TABLE=Pattern.compile("(?is)<table\\b[^>]*>(.*?)</table\\s*>");
 private static final Pattern ROW=Pattern.compile("(?is)<tr\\b[^>]*>(.*?)</tr\\s*>");
 private static final Pattern CELL=Pattern.compile("(?is)<(td|th)\\b([^>]*)>(.*?)</\\1\\s*>");
 private static final Pattern PLAZA=Pattern.compile("(?i)^(?:Praça\\s+|P\\s*)([0-9]+)$");
 private static final Pattern MONEY=Pattern.compile("(?:R\\$\\s*)?([0-9]{1,5},[0-9]{2})");
 public record Candidate(OfficialSources.Source source,Instant fetchedAt,String tableHash,int tableNumber,String plazaId,long cents,String rawCell){}
 public record RawCandidate(Instant fetchedAt,String tableHash,int tableNumber,int plazaNumber,long cents,String rawCell){}
 public record RawResult(List<RawCandidate> candidates,List<String> warnings){public RawResult{candidates=List.copyOf(candidates);warnings=List.copyOf(warnings);}}
 public record Result(List<Candidate> candidates,List<String> warnings){public Result{candidates=List.copyOf(candidates);warnings=List.copyOf(warnings);}}
 private static String plain(String s){
  return HtmlEntities.decode(s.replaceAll("(?is)<[^>]*>"," ")).replace("&nbsp;"," ").replace("&#160;"," ").replace("&#xa0;"," ").replace("&ccedil;","ç").replace("&atilde;","ã").replace("&amp;","&").replace('\u00a0',' ').replaceAll("\\s+"," ").strip();
 }
 private static String hash(String s){try{byte[] h=MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));StringBuilder out=new StringBuilder();for(byte b:h)out.append(String.format(Locale.ROOT,"%02x",b&255));return out.toString();}catch(Exception e){throw new IllegalStateException(e);}}
 public static Result parse(OfficialSources.Retrieved input){
  Objects.requireNonNull(input);
  if(input.source()!=OfficialSources.Source.ANTT_RIOSP&&input.source()!=OfficialSources.Source.ANTT_RIOMINAS)return new Result(List.of(),List.of("Formato de concessionária não suportado"));
  var raw=parseRaw(input.html(),input.fetchedAt());
  var candidates=new ArrayList<Candidate>();
  for(var c:raw.candidates())candidates.add(new Candidate(input.source(),c.fetchedAt(),c.tableHash(),c.tableNumber(),String.format(Locale.ROOT,"%s.P%02d",input.source()==OfficialSources.Source.ANTT_RIOSP?"riosp":"riominas",c.plazaNumber()),c.cents(),c.rawCell()));
  return new Result(candidates,raw.warnings());
 }
 static RawResult parseRaw(String html,Instant fetchedAt){
  Objects.requireNonNull(html);Objects.requireNonNull(fetchedAt);var candidates=new ArrayList<RawCandidate>();var warnings=new ArrayList<String>();
  if(html.length()>2_000_000)return new RawResult(List.of(),List.of("Conteúdo extenso"));
  html=html.replaceAll("(?is)<!--.*?-->|<script\\b[^>]*>.*?</script\\s*>|<style\\b[^>]*>.*?</style\\s*>","");
  Matcher tables=TABLE.matcher(html);int number=0;
  while(tables.find()){
   number++;String table=tables.group(1);Matcher rows=ROW.matcher(table);List<String> header=null;int matches=0;List<String> category=null;
   while(rows.find()){
    Matcher cells=CELL.matcher(rows.group(1));var row=new ArrayList<String>();boolean unsupportedSpan=false;
    while(cells.find()){
     String attrs=cells.group(2);
     if(attrs.matches("(?is).*\\b(?:rowspan|colspan)\\s*=\\s*['\"]?(?:[2-9]|[1-9][0-9]+).*"))unsupportedSpan=true;
     row.add(plain(cells.group(3)));
    }
    if(row.stream().anyMatch(x->PLAZA.matcher(x).matches())){if(header!=null||unsupportedSpan){header=null;break;}header=row;}
    if(row.size()>=6&&row.get(0).equals("1")&&row.get(1).toLowerCase(Locale.ROOT).contains("automóvel")&&row.get(2).equals("2")&&row.get(3).equalsIgnoreCase("Simples")&&(row.get(4).equals("1")||row.get(4).equals("1,0"))){matches++;category=unsupportedSpan?null:row;}
   }
   if(header==null||category==null||matches!=1)continue;
   // Official layouts use a plaza-only second header row or five leading blank cells.
   int offset=header.size()==category.size()?0:5;
   if(header.size()+offset!=category.size()) {warnings.add("Tabela "+number+": dimensões incompatíveis");continue;}
   var local=new ArrayList<RawCandidate>();var ids=new HashSet<Integer>();boolean invalid=false;String digest=hash(table);
   for(int i=0;i<header.size();i++){
    Matcher p=PLAZA.matcher(header.get(i));if(!p.matches()){if(header.get(i).isBlank())continue;if(i+offset>=5&&!header.get(i).matches("(?iu)(?:P|Praça\\s+)[0-9]+\\s+FDS(?:\\s*\\[?[0-9]+\\]?)?")){invalid=true;break;}continue;}
    int index=i+offset;if(index<5){invalid=true;break;}
    int plaza;try{plaza=Integer.parseInt(p.group(1));}catch(NumberFormatException e){invalid=true;break;}
    String cell=category.get(index);Matcher money=MONEY.matcher(cell);
    if(!ids.add(plaza)||!money.matches()){invalid=true;break;}
    long cents=new BigDecimal(money.group(1).replace(',','.')).movePointRight(2).longValueExact();
    local.add(new RawCandidate(fetchedAt,digest,number,plaza,cents,cell));
   }
   if(invalid||local.isEmpty())warnings.add("Tabela "+number+": formato ambíguo ou valor inválido");else candidates.addAll(local);
  }
  if(candidates.isEmpty())warnings.add("Nenhuma tarifa reconhecida com segurança");
  else warnings.add("Tarifas candidatas: vigência, direção, categoria e confronto com concessionária ainda exigem validação");
  return new RawResult(candidates,warnings);
 }
}
