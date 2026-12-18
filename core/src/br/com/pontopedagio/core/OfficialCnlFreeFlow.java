package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

/** Reviewed CNL locations and full fares. Coordinates and north/south mapping remain unverified. */
public final class OfficialCnlFreeFlow {
 private OfficialCnlFreeFlow(){}
 private record Site(String id,String city,String road,int km,String direction,String price,boolean monitor){}
 private static final List<Site> SITES=List.of(
  new Site("p01-n","Arujá","SP-088",37150,"Norte","1.63",false),
  new Site("p01-s","Arujá","SP-088",37780,"Sul","1.63",false),
  new Site("p02-n","Mogi das Cruzes","SP-088",41600,"Norte","2.08",false),
  new Site("p02-s","Mogi das Cruzes","SP-088",40800,"Sul","2.08",false),
  new Site("p03","Bertioga","SP-098",92740,"Norte e Sul","7.27",false),
  new Site("p04","Santos","SP-055",236000,"Leste e Oeste","6.07",false),
  new Site("p05","Miracatu","SP-055",389560,"Leste e Oeste","5.85",false),
  new Site("p06","Itariri","SP-055",369860,"Leste e Oeste","",true),
  new Site("p07","Itariri","SP-055",360200,"Leste e Oeste","",true)
 );
 private static final LocalDate START=LocalDate.of(2026,11,1);
 private static boolean concession(String name){
  return Set.of("cnl","novo_litoral","concessionaria_novo_litoral","consorcio_novo_litoral").contains(NationalPlazaCatalog.norm(name));
 }
 /** Fixed full fares for the three bidirectional sites without a published partial scope.
  * Local road evidence is still required by FixedFreeFlowRules before charging. */
 public static boolean hasRule(NationalTollCatalog.Toll t){
  return SITES.stream().filter(s->Set.of("p03","p04","p05").contains(s.id())).anyMatch(s->
   t.id().equals("cnl-"+s.id())&&t.uf().equals("SP")&&t.road().equals(s.road())&&t.kmMeters()==s.km()&&
   concession(t.concession())&&TollSemantics.confirmedActive(t)&&TollSemantics.kind(t)==TollSemantics.Kind.FREE_FLOW&&
   t.sourceKind()==NationalTollCatalog.SourceKind.OFFICIAL_OPERATOR&&t.sourceUrl().equals(ChatGptTollLessons.CNL_OPERATOR)&&
   new BigDecimal(s.price()).equals(t.carTariff()));
 }
 /** Changed source pages require review before any CNL tariff can be used. */
 public static NationalTollCatalog.Catalog invalidate(NationalTollCatalog.Catalog catalog,boolean sourceChanged){
  if(!sourceChanged)return catalog;
  var rows=new ArrayList<NationalTollCatalog.Toll>();
  for(var t:catalog.tolls()){
   if(t.uf().equals("SP")&&concession(t.concession()))
    t=new NationalTollCatalog.Toll(t.id(),t.name(),t.concession(),t.road(),t.uf(),t.municipality(),t.kmMeters(),
     t.latitude(),t.longitude(),t.regulator(),t.direction(),t.type(),t.status(),Map.of(),null,null,
     NationalTollCatalog.SourceKind.AUXILIARY,t.sourceUrl(),t.retrievedAt(),List.of(),t.holds());
   rows.add(t);
  }
  return new NationalTollCatalog.Catalog(rows,catalog.retrievedAt(),catalog.rejected(),catalog.coveredUfs());
 }
 /** Add only absent identities. No invented coordinates or direction conversions. */
 public static NationalTollCatalog.Catalog apply(NationalTollCatalog.Catalog catalog){
  var rows=new ArrayList<>(catalog.tolls());
  for(var s:SITES){
   boolean exists=rows.stream().anyMatch(t->t.uf().equals("SP")&&t.road().equals(s.road())&&
    t.kmMeters()==s.km()&&concession(t.concession()));
   if(exists)continue;
   var prices=s.monitor()?Map.<String,BigDecimal>of():Map.of("categoria_1",new BigDecimal(s.price()));
   rows.add(new NationalTollCatalog.Toll("cnl-"+s.id(),"CNL "+s.id().toUpperCase(Locale.ROOT)+" - "+s.city(),
    "Concessionária Novo Litoral",s.road(),"SP",s.city(),s.km(),"","","ARTESP",s.direction(),
    s.monitor()?"Validador técnico - não tarifável":"Free Flow","Ativa",prices,START,null,
    NationalTollCatalog.SourceKind.OFFICIAL_OPERATOR,ChatGptTollLessons.CNL_OPERATOR,ChatGptTollLessons.OBSERVED));
  }
  return new NationalTollCatalog.Catalog(rows,catalog.retrievedAt(),catalog.rejected(),catalog.coveredUfs());
 }
}
