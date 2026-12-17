package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

public class OfficialFreeFlowCatalogTest {
 static int n;static void ok(boolean value){if(!value)throw new AssertionError("falha "+n);n++;}
 public static void main(String[] args){
  String page="""
   02 BR-116/SP — Presidente Dutra Em operação · RioSP · 10 pórticos
   km 206 Guarulhos · cresc. km 210,2 Guarulhos · decr.
   03 BR-381/MG — Vale do Aço
   km 176,55 Governador Valadares
   """;
  var parsed=OfficialFreeFlowCatalog.parse(page,Instant.EPOCH);
  ok(parsed.rawRows()==3);ok(parsed.rejected()==0);ok(parsed.catalog().tolls().size()==3);
  var first=parsed.catalog().tolls().stream().filter(t->t.road().equals("BR-116")&&t.kmMeters()==206000).findFirst().orElseThrow();
  ok(first.uf().equals("SP"));ok(first.direction().equals("Crescente"));ok(first.carTariff()==null);ok(NationalCatalogQuality.freeFlow(first));
  var exactAuxiliary=new NationalTollCatalog.Toll("aux-exact",first.name(),"RioSP","BR-116","SP","Guarulhos",206000,"-23.4","-46.2","ANTT","Crescente","Free Flow","Ativa",
   Map.of("categoria_1",new BigDecimal("1.00")),null,null,NationalTollCatalog.SourceKind.AUXILIARY,"https://aux",Instant.EPOCH);
  var merged=NationalTollCatalog.merge(List.of(new NationalTollCatalog.Catalog(List.of(exactAuxiliary),Instant.EPOCH,0,Set.of("SP")),parsed.catalog()),Instant.EPOCH);
  ok(merged.tolls().size()==3);
  var mergedPortal=merged.tolls().stream().filter(t->t.road().equals("BR-116")&&t.kmMeters()==206000).findFirst().orElseThrow();
  ok(mergedPortal.latitude().equals("-23.4"));ok(mergedPortal.sourceUrl().contains(OfficialFreeFlowCatalog.SOURCE_URL));
  var distinctRelation=new NationalTollCatalog.Toll("aux-relation","Free Flow PPF001 - PFS001","RioSP","BR-116","SP","Guarulhos",206000,"-23.4","-46.2","ANTT","Crescente","Free Flow","Ativa",
   Map.of(),null,null,NationalTollCatalog.SourceKind.AUXILIARY,"https://aux/relation",Instant.EPOCH);
  var relations=NationalTollCatalog.merge(List.of(parsed.catalog(),new NationalTollCatalog.Catalog(List.of(distinctRelation),Instant.EPOCH,0,Set.of("SP"))),Instant.EPOCH);
  ok(relations.tolls().size()==4);ok(relations.tolls().stream().anyMatch(t->t.name().equals("Free Flow PPF001 - PFS001")));
  System.out.println(n+" verificações do catálogo oficial Free Flow aprovadas");
 }
}
