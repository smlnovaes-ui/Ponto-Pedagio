package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.net.URI;
import java.time.*;
import java.util.*;
import java.util.regex.*;

/** Reads explicit Free Flow tables from state acts. A tariff reference never proves a route traversal. */
public final class StateFreeFlowTables {
 private StateFreeFlowTables(){}
 public record Reference(String portal,TariffReconciliation.Scope scope,BigDecimal full,LocalDate from,URI source,int act){}
 private static final List<String> MONTHS=List.of("janeiro","fevereiro","marco","abril","maio","junho","julho","agosto","setembro","outubro","novembro","dezembro");
 private static final Pattern DATE=Pattern.compile("vigencia a partir de (\\d{1,2})[º°o]? de ("+String.join("|",MONTHS)+") de (20\\d{2})");
 private static final Pattern NUM=Pattern.compile("vigencia a partir de (\\d{2})/(\\d{2})/(20\\d{2})");
 private static final Pattern KM=Pattern.compile("0*(\\d{1,3})\\+(\\d{3})");
 private static final Pattern MONEY=Pattern.compile("r\\$\\s*(\\d{1,4},\\d{2})");
 private static String norm(String s){return RegulatoryActReader.normalized(s).strip().replaceAll("\\s+"," ");}
 public static List<Reference> parse(StateTariffReader.State state,URI source,String text){
  if(state==StateTariffReader.State.PR||!StateTariffReader.allowed(source)||text==null||text.length()>500000)return List.of();
  try{
   String n=norm(text),agency=state==StateTariffReader.State.MG?"artemig":"agetransp";
   var act=Pattern.compile("deliberacao "+agency+" n[º°o.]?\\s*(\\d{1,5})").matcher(n);
   if(!act.find()||!n.matches("(?s).*(free flow|fluxo livre|cobranca eletronica).*")||
      n.matches("(?s).*(suspensao dos efeitos|suspender os efeitos|revogada|anulada).*"))return List.of();
   int number=Integer.parseInt(act.group(1));
   var dates=new HashSet<LocalDate>();var d=DATE.matcher(n);
   while(d.find())dates.add(LocalDate.of(Integer.parseInt(d.group(3)),MONTHS.indexOf(d.group(2))+1,Integer.parseInt(d.group(1))));
   var num=NUM.matcher(n);while(num.find())dates.add(LocalDate.of(Integer.parseInt(num.group(3)),Integer.parseInt(num.group(2)),Integer.parseInt(num.group(1))));
   if(dates.size()!=1)return List.of();LocalDate from=dates.iterator().next();
   String concession="";
   var out=new ArrayList<Reference>();boolean section=false,header=false;
   for(String line:text.split("\\R")){
    String raw=RegulatoryActReader.normalized(line).strip();
    if(raw.startsWith("concessionaria:")){concession=raw.substring("concessionaria:".length()).strip();header=false;continue;}
    String[] cells=Arrays.stream(raw.split("\\s*\\|\\s*|\\s{2,}",-1)).map(StateFreeFlowTables::norm).toArray(String[]::new);
    if(cells.length>=5&&cells[0].equals("rodovia")&&cells[1].equals("km")&&cells[2].equals("portico")){
     section=cells.length==7&&cells[3].equals("entrada")&&cells[4].equals("saida")&&cells[5].equals("sentido")&&cells[6].equals("tarifa integral automovel");
     header=section||cells.length==5&&cells[3].equals("sentido")&&cells[4].equals("tarifa integral automovel");continue;
    }
    if(!header||concession.isBlank()||!n.contains(concession)||cells.length!=(section?7:5))continue;
    var km=KM.matcher(cells[1]);var price=MONEY.matcher(cells[cells.length-1]);
    if(!cells[0].matches("(?:sp|rj|mg|br)-\\d{3}")||!km.matches()||!price.matches()||cells[2].isBlank())continue;
    int meters=Integer.parseInt(km.group(1))*1000+Integer.parseInt(km.group(2));
    var scope=new TariffReconciliation.Scope(state.name(),concession,cells[0],meters,1,
     section?TariffReconciliation.Rule.SECTION:TariffReconciliation.Rule.PASSAGE,cells[section?5:3],
     section?cells[3]:"",section?cells[4]:"");
    out.add(new Reference(cells[2],scope,new BigDecimal(price.group(1).replace(',','.')),from,source,number));
   }
   return List.copyOf(out);
  }catch(RuntimeException ex){return List.of();}
 }
}
