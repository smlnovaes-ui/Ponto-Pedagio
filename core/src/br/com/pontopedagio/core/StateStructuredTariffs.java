package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.net.URI;
import java.time.*;
import java.util.*;
import java.util.regex.*;

/** Reads explicitly labelled physical-plaza tables in state acts, independent of concession name. */
public final class StateStructuredTariffs {
 private StateStructuredTariffs(){}
 private static final List<String> MONTHS=List.of("janeiro","fevereiro","marco","abril","maio","junho","julho","agosto","setembro","outubro","novembro","dezembro");
 private static final Pattern DATE=Pattern.compile("vigencia a partir de (\\d{1,2})[º°o]? de ("+String.join("|",MONTHS)+") de (20\\d{2})");
 private static final Pattern NUM=Pattern.compile("vigencia a partir de (\\d{2})/(\\d{2})/(20\\d{2})");
 private static final Pattern KM=Pattern.compile("0*(\\d{1,3})\\+(\\d{3})");
 private static final Pattern MONEY=Pattern.compile("r\\$\\s*(\\d{1,4},\\d{2})");
 private static String norm(String s){return RegulatoryActReader.normalized(s).strip().replaceAll("\\s+"," ");}
 private static String words(String s){return NationalPlazaCatalog.norm(s).replace('_',' ');}
 public static List<TariffRevisionLedger.Revision> parse(StateTariffReader.State state,URI source,byte[] bytes,
       String text,Instant observed,NationalTollCatalog.Catalog catalog){
  if(state==StateTariffReader.State.PR||!StateTariffReader.allowed(source)||bytes.length==0||text==null||
     text.length()>500000||observed==null||observed.equals(Instant.EPOCH))return List.of();
  try{
   String body=norm(text);
   String agency=state==StateTariffReader.State.MG?"artemig":"agetransp";
   if(!body.contains("deliberacao "+agency)||!body.contains("tarifa")||
      body.matches("(?s).*(suspensao dos efeitos|suspender os efeitos|revogacao|revogada|anulada|anular).*"))return List.of();
   var dates=new HashSet<LocalDate>();var d=DATE.matcher(body);
   while(d.find())dates.add(LocalDate.of(Integer.parseInt(d.group(3)),MONTHS.indexOf(d.group(2))+1,Integer.parseInt(d.group(1))));
   var n=NUM.matcher(body);while(n.find())dates.add(LocalDate.of(Integer.parseInt(n.group(3)),Integer.parseInt(n.group(2)),Integer.parseInt(n.group(1))));
   if(dates.size()!=1)return List.of();LocalDate from=dates.iterator().next();
   boolean table=false;var prices=new LinkedHashMap<String,TariffRevisionLedger.Revision>();var conflicts=new HashSet<String>();
   String hash=TariffSourceMonitor.digest(bytes);
   for(String line:text.split("\\R")){
    String[] cells=Arrays.stream(line.split("[|;]",-1)).map(StateStructuredTariffs::norm).toArray(String[]::new);
    if(cells.length!=4){if(!line.isBlank())table=false;continue;}
    if(cells[0].equals("rodovia")&&cells[1].equals("km")&&cells[2].matches("praca(?: de pedagio)?")&&
       cells[3].matches("(?:tarifa integral (?:de )?)?(?:automovel|categoria 1)")){table=true;continue;}
    if(!table)continue;
    var km=KM.matcher(cells[1]);var money=MONEY.matcher(cells[3]);
    if(!km.matches()||!money.matches())continue;
    int meters=Integer.parseInt(km.group(1))*1000+Integer.parseInt(km.group(2));
    String name=words(cells[2]),concessionContext=" "+words(body)+" ";
    for(var t:catalog.tolls()){
     if(!t.uf().equals(state.name())||!t.road().equalsIgnoreCase(cells[0])||t.kmMeters()!=meters||
        !words(t.name()).equals(name)||!TollSemantics.confirmedActive(t)||TollSemantics.kind(t)!=TollSemantics.Kind.PHYSICAL||
        t.concession().isBlank()||!concessionContext.contains(" "+words(t.concession())+" ")||
        t.validFrom()!=null&&from.isBefore(t.validFrom()))continue;
     var price=new BigDecimal(money.group(1).replace(',','.'));
     if(from.equals(t.validFrom())&&t.carTariff()!=null&&price.compareTo(t.carTariff())!=0&&
        !TariffReconciliation.mayReplaceOperator(t,from,price,source))continue;
     var r=new TariffRevisionLedger.Revision(TariffRevisionLedger.Identity.of(t),from,null,price,source,hash,observed);
     var old=prices.putIfAbsent(t.id(),r);if(old!=null&&old.price().compareTo(price)!=0)conflicts.add(t.id());
    }
   }
   conflicts.forEach(prices::remove);return List.copyOf(prices.values());
  }catch(RuntimeException ex){return List.of();}
 }
}
