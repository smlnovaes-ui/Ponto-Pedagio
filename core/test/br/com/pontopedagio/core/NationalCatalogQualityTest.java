package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

public class NationalCatalogQualityTest {
 static int n;static void ok(boolean value){if(!value)throw new AssertionError("falha "+n);n++;}
 static NationalTollCatalog.Toll toll(String id,String name,String road,String uf,String city,int km,String lat,String lon,String direction,String type,Map<String,BigDecimal> tariffs){
  return new NationalTollCatalog.Toll(id,name,"Concessionária",road,uf,city,km,lat,lon,"Regulador",direction,type,"Ativa",tariffs,
   null,null,NationalTollCatalog.SourceKind.OFFICIAL_ANTT,"https://fonte/"+id,Instant.EPOCH);
 }
 public static void main(String[] args){
  var catalog=new NationalTollCatalog.Catalog(List.of(
   toll("ok","Praça Boa","BR-116","SP","Lorena",1000,"-22.70","-45.10","Crescente","Praça física",Map.of("categoria_1",new BigDecimal("10.00"))),
   toll("coord","Praça Sem Coordenada","BR-116","SP","Taubaté",2000,"","","Crescente","Praça física",Map.of("categoria_1",new BigDecimal("5.00"))),
   toll("p3a","P3","BR-040","MG","Juiz de Fora",816700,"-21.70","-43.30","","Praça física",Map.of()),
   toll("p3b","P3","BR-040","MG","Juiz de Fora",819379,"-21.71","-43.31","","Praça física",Map.of("categoria_1",new BigDecimal("21.00"))),
   toll("free","Pórtico","BR-116","SP","Guarulhos",206000,"","","Crescente","Free Flow",Map.of())
  ),Instant.EPOCH,0,Set.of("SP","MG"));
  var report=NationalCatalogQuality.inspect(catalog,LocalDate.of(2026,12,17));
  ok(report.records()==5);ok(report.physical()==4);ok(report.freeFlow()==1);ok(report.coordinates()==3);
  ok(report.carTariffs()==3);ok(report.currentCarTariffs()==3);ok(report.blockers()==1);ok(report.duplicateCandidates()==1);
  ok(report.state("MG").orElseThrow().missingCarTariffs()==1);
  ok(report.issues().stream().anyMatch(i->i.kind()==NationalCatalogQuality.IssueKind.MISSING_COORDINATE));
  ok(report.issues().stream().anyMatch(i->i.kind()==NationalCatalogQuality.IssueKind.FREE_FLOW_RULE_PENDING));
  ok(report.issues().stream().anyMatch(i->i.kind()==NationalCatalogQuality.IssueKind.DUPLICATE_CANDIDATE&&i.tollId().equals("p3a")));
  ok(report.summary().contains("5 registros"));
  System.out.println(n+" verificações de qualidade do catálogo nacional aprovadas");
 }
}
