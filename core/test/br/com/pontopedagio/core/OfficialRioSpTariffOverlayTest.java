package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

public class OfficialRioSpTariffOverlayTest {
 static int n;
 static void ok(boolean value){if(!value)throw new AssertionError("falha "+n);n++;}
 static NationalTollCatalog.Toll toll(String id,String name,int km,BigDecimal tariff,String type){
  return new NationalTollCatalog.Toll(id,name,"RioSP","BR-116","SP","SP",km,"-23.30","-46.01","ANTT","Crescente",type,"Ativa",
   Map.of("categoria_1",tariff),null,null,NationalTollCatalog.SourceKind.AUXILIARY,"https://base.exemplo",Instant.EPOCH);
 }
 static NationalTollCatalog.Toll byName(NationalTollCatalog.Catalog catalog,String name){
  return catalog.tolls().stream().filter(t->t.name().equals(name)).findFirst().orElseThrow();
 }
 public static void main(String[] args){
  String headers="";
  String values="";
  for(int p=1;p<=10;p++)headers+="<th>Praça "+p+"</th>";
  headers+="<th></th>";
  long[] cents={460,460,460,820,820,1710,1470,490,490,490};
  for(long value:cents)values+="<td>"+String.format(java.util.Locale.ROOT,"%.2f",value/100d).replace('.',',')+"</td>";
  values+="<td></td>";
  String html="<table><tr>"+headers+"</tr><tr><td>1</td><td>Automóvel, caminhonete e furgão</td><td>2</td><td>Simples</td><td>1,0</td>"+values+"</tr></table>";
  var source=new NationalTollCatalog.Catalog(List.of(
   toll("a","Arujá Sul",204300,new BigDecimal("4.50"),"Praça física"),
   toll("g","Guararema Sul",180700,new BigDecimal("4.50"),"Praça física"),
   toll("j","Jacareí Sul",165100,new BigDecimal("8.10"),"Praça física"),
   toll("m","Moreira César Sul",87000,new BigDecimal("16.90"),"Praça física"),
   toll("f","Free Flow Arujá",206000,new BigDecimal("4.50"),"Free Flow")
  ),Instant.EPOCH,0,Set.of("SP"));
  var result=OfficialRioSpTariffOverlay.apply(source,html,Instant.EPOCH);
  ok(result.updated()==4);
  ok(result.tableTariffs().get(1).equals(new BigDecimal("4.60")));
  ok(byName(result.catalog(),"Arujá Sul").carTariff().equals(new BigDecimal("4.60")));
  ok(byName(result.catalog(),"Guararema Sul").carTariff().equals(new BigDecimal("4.60")));
  ok(byName(result.catalog(),"Jacareí Sul").carTariff().equals(new BigDecimal("8.20")));
  ok(byName(result.catalog(),"Moreira César Sul").carTariff().equals(new BigDecimal("17.10")));
  ok(byName(result.catalog(),"Free Flow Arujá").carTariff().equals(new BigDecimal("4.50")));
  var original=toll("dated","Arujá Sul",204300,new BigDecimal("4.50"),"Praça física");
  var dated=new NationalTollCatalog.Toll(original.id(),original.name(),original.concession(),original.road(),original.uf(),
   original.municipality(),original.kmMeters(),original.latitude(),original.longitude(),original.regulator(),original.direction(),
   original.type(),original.status(),original.tariffs(),java.time.LocalDate.of(2026,1,1),null,
   NationalTollCatalog.SourceKind.OFFICIAL_ANTT,"https://www.gov.br/antt",Instant.parse("2026-01-01T12:00:00Z"));
  var conflict=OfficialRioSpTariffOverlay.apply(new NationalTollCatalog.Catalog(List.of(dated),Instant.EPOCH,0,Set.of("SP")),html,Instant.now());
  ok(conflict.matched()==1&&conflict.updated()==0&&!conflict.warnings().isEmpty());
  ok(conflict.catalog().tolls().get(0).carTariff().equals(new BigDecimal("4.50")));
  System.out.println(n+" verificações da sobreposição tarifária oficial RioSP aprovadas");
 }
}
