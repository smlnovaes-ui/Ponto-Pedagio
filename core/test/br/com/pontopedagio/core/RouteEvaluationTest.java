package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.time.*;
import java.nio.file.*;
import java.util.*;

public class RouteEvaluationTest {
 static final LocalDate DAY=LocalDate.of(2026,12,18);
 static void check(boolean b,String message){if(!b)throw new AssertionError(message);}
 static NationalTollCatalog.Toll toll(String id,String road,int km,double lon,String direction,String status,String price){
  return new NationalTollCatalog.Toll(id,id,"Concessão de teste",road,"SP","",-0+km,"-23.00000",
   String.format(Locale.ROOT,"%.6f",lon),"ARTESP",direction,"Praça física",status,
   price==null?Map.of():Map.of("categoria_1",new BigDecimal(price)),DAY.minusDays(1),null,
   NationalTollCatalog.SourceKind.OFFICIAL_STATE,"https://www.artesp.sp.gov.br/fixture",Instant.parse("2026-12-18T12:00:00Z"));
 }
 static OpenRouting.Geometry geometry(double start,boolean reverse){
  var a=new GeoRouteMatcher.Coordinate(-23,start);var b=new GeoRouteMatcher.Coordinate(-23,start+.008);
  var points=reverse?List.of(b,a):List.of(a,b);
  return new OpenRouting.Geometry(points,800,60,List.of(new RouteRoadHints.Step(Set.of("SP-070"),"SP-070",points,60)));
 }
 public static void main(String[] args)throws Exception{
  int count=0;
  // Synthetic fixtures with independent expected IDs, totals and blocking behavior.
  for(int location=0;location<5;location++)for(int variant=0;variant<5;variant++){
   double start=-46+location*.02;String prefix="s"+location+"-"+variant;
   String a=prefix+"-A",b=prefix+"-B";
   var first=toll(a,"SP-070",100000,start+.002,variant==1?"Crescente":"Ambos","Ativa","5.20");
   var second=toll(b,"SP-070",101000,start+.006,"Ambos","Ativa",variant==4?null:"7.30");
   var anchor=toll(prefix+"-anchor","SP-070",103000,start+.014,"Ambos","Ativa","1.00");
   var tolls=new ArrayList<>(List.of(first,second,anchor));
   if(variant==2)tolls.add(toll(prefix+"-inactive","SP-070",102000,start+.004,"Ambos","Inativa","99.00"));
   if(variant==3)tolls.add(toll(prefix+"-parallel","SP-150",102000,start+.004,"Ambos","Ativa","99.00"));
   var catalog=new NationalTollCatalog.Catalog(tolls,Instant.EPOCH,0,Set.of("SP"));
   for(boolean reverse:List.of(false,true)){
    List<String> ids=reverse?(variant==1?List.of(b):List.of(b,a)):List.of(a,b);
    BigDecimal total=new BigDecimal(variant==4?"5.20":reverse&&variant==1?"7.30":"12.50");
    var result=RouteEvaluation.compare(prefix+(reverse?" volta":" ida"),geometry(start,reverse),catalog,DAY,
     new RouteEvaluation.Expected(ids,total,variant!=4));
    check(result.passed(),result.name()+" "+result.detail());count++;
   }
  }
  var assets=Path.of("../app/src/main/assets");
  var artesp=OfficialArtespLocations.parse(Files.readString(assets.resolve("artesp-locais-v1.tsv")));
  var catalog=BundledCatalog.apply(NationalTollCatalog.decode(Files.readString(assets.resolve("national-toll-catalog-v1.snapshot"))),
   artesp,Files.readString(assets.resolve("nova381-pedagios-2026-12-17.json")));
  var smoke=RouteEvaluation.cachedSmoke(p->Files.readString(assets.resolve(p)),catalog,DAY);
  check(smoke.passed()==smoke.checks().size(),smoke.summary());
  check(count==50&&smoke.checks().size()==12,"Quantidade");
  System.out.println(count+" trechos sintéticos com resultados esperados; "+smoke.summary()+" em geometrias reais em cache");
 }
}
