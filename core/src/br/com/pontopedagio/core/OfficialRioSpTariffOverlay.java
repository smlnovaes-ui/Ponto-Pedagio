package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

/**
 * Applies the live ANTT RioSP Category 1 table to the local catalog during a
 * catalog refresh. The mapping is concession-wide, never a route-specific
 * exception, and Free Flow rows remain separate.
 */
public final class OfficialRioSpTariffOverlay {
 private OfficialRioSpTariffOverlay(){}

 public static final String SOURCE_URL=OfficialSources.Source.ANTT_RIOSP.url;

 public record Result(NationalTollCatalog.Catalog catalog,int updated,int matched,Map<Integer,BigDecimal> tableTariffs,List<String> warnings){
  public Result{
   Objects.requireNonNull(catalog);
   tableTariffs=Map.copyOf(tableTariffs);
   warnings=List.copyOf(warnings);
   if(updated<0)throw new IllegalArgumentException("quantidade inválida");
  }
 }

 public static Result apply(NationalTollCatalog.Catalog catalog,String html,Instant fetchedAt){
  Objects.requireNonNull(catalog);Objects.requireNonNull(html);Objects.requireNonNull(fetchedAt);
  var parsed=AnttTableReader.parse(new OfficialSources.Retrieved(OfficialSources.Source.ANTT_RIOSP,fetchedAt,html));
  var raw=new TreeMap<Integer,Set<Long>>();
  for(var candidate:parsed.candidates()){
   String key=candidate.plazaId();
   if(!key.startsWith("riosp.P"))continue;
   try{raw.computeIfAbsent(Integer.parseInt(key.substring("riosp.P".length())),ignored->new LinkedHashSet<>()).add(candidate.cents());}
   catch(NumberFormatException ignored){}
  }
  var warnings=new ArrayList<String>();
  var prices=new TreeMap<Integer,BigDecimal>();
  for(var entry:raw.entrySet()){
   if(entry.getValue().size()!=1){warnings.add("RioSP P"+entry.getKey()+": tabela ambígua");continue;}
   prices.put(entry.getKey(),BigDecimal.valueOf(entry.getValue().iterator().next(),2));
  }
  if(prices.isEmpty()){
   warnings.add("Tabela oficial RioSP sem tarifas de automóvel reconhecidas");
   return new Result(catalog,0,0,prices,warnings);
  }

  int updated=0,matched=0;var rows=new ArrayList<NationalTollCatalog.Toll>();
  for(var toll:catalog.tolls()){
   int plaza=rioSpPlaza(toll);BigDecimal price=prices.get(plaza);
   if(price==null){rows.add(toll);continue;}
   matched++;
   // A changed table alone cannot establish when a new price takes effect.
   if(toll.validFrom()!=null&&toll.carTariff()!=null&&toll.carTariff().compareTo(price)!=0){
    warnings.add("RioSP P"+plaza+": alteração sem ato e vigência conciliados");
    rows.add(toll);continue;
   }
   var tariffs=new LinkedHashMap<>(toll.tariffs());
   BigDecimal before=tariffs.put("categoria_1",price);
   boolean changed=!price.equals(before)||toll.sourceKind()!=NationalTollCatalog.SourceKind.OFFICIAL_ANTT||!toll.sourceUrl().contains(SOURCE_URL);
   rows.add(new NationalTollCatalog.Toll(toll.id(),toll.name(),toll.concession(),toll.road(),toll.uf(),toll.municipality(),
    toll.kmMeters(),toll.latitude(),toll.longitude(),toll.regulator(),toll.direction(),toll.type(),toll.status(),tariffs,
    toll.validFrom(),toll.validTo(),NationalTollCatalog.SourceKind.OFFICIAL_ANTT,join(toll.sourceUrl(),SOURCE_URL),fetchedAt));
   if(changed)updated++;
  }
  return new Result(new NationalTollCatalog.Catalog(rows,fetchedAt,catalog.rejected(),catalog.coveredUfs()),updated,matched,prices,warnings);
 }

 private static int rioSpPlaza(NationalTollCatalog.Toll toll){
  if(isFreeFlow(toll)||!isRioSp(toll))return 0;
  String name=NationalPlazaCatalog.norm(toll.name());
  if(name.startsWith("aruja_rodoanel"))return 2;
  if(name.startsWith("aruja"))return 1;
  if(name.startsWith("guararema"))return 3;
  if(name.startsWith("jacarei")&&name.contains("cabine"))return 5;
  if(name.startsWith("jacarei"))return 4;
  if(name.contains("moreira_cesar"))return 6;
  if(name.startsWith("itatiaia"))return 7;
  if(name.startsWith("paraty"))return 8;
  if(name.startsWith("mangaratiba"))return 9;
  if(name.startsWith("itaguai"))return 10;
  return 0;
 }
 private static boolean isFreeFlow(NationalTollCatalog.Toll toll){return TollSemantics.kind(toll)!=TollSemantics.Kind.PHYSICAL;}
 private static boolean isRioSp(NationalTollCatalog.Toll toll){
  String concession=NationalPlazaCatalog.norm(toll.concession()).replace("_","");
  return concession.contains("riosp")||toll.sourceUrl().toLowerCase(Locale.ROOT).contains("ccr-rio-sp");
 }
 private static String join(String before,String official){
  if(before==null||before.isBlank())return official;
  return before.contains(official)?before:before+" | "+official;
 }
}
