package br.com.pontopedagio.core;

import java.time.LocalDate;
import java.util.*;

/** Coverage gaps are independent of the legacy tariff-blocker count. */
public final class NationalCoverageAudit {
 private NationalCoverageAudit(){}
 public static final double LORENA_LAT=-22.7309,LORENA_LON=-45.1246,RADIUS_KM=1000;
 public record Row(NationalTollCatalog.Toll toll,String location,String radius,Double distanceKm,List<String> gaps){
  public Row{gaps=List.copyOf(gaps);}
 }
 public record StateCoverage(String uf,long active,long withoutGaps,long withGaps,long gapsWithinRadius,long gapsUnknownRadius){}
 public record Report(List<Row> rows){
  public Report{rows=List.copyOf(rows);}
  public long withGap(String gap){return rows.stream().filter(r->r.gaps().contains(gap)).count();}
  public long activeWithGaps(){return rows.stream().filter(r->TollSemantics.active(r.toll())&&!r.gaps().isEmpty()).count();}
  public long gapInRadius(){return rows.stream().filter(r->r.radius().equals("DENTRO")&&!r.gaps().isEmpty()).count();}
  public long gapUnknownRadius(){return rows.stream().filter(r->r.radius().equals("INDETERMINADO")&&!r.gaps().isEmpty()).count();}
  public List<StateCoverage> primaryStates(){
   return CoveragePriority.PRIMARY.stream().map(uf->{
    var active=rows.stream().filter(r->r.toll().uf().equals(uf)&&TollSemantics.active(r.toll())&&
     TollSemantics.kind(r.toll())!=TollSemantics.Kind.NON_CHARGE).toList();
    long gaps=active.stream().filter(r->!r.gaps().isEmpty()).count();
    return new StateCoverage(uf,active.size(),active.size()-gaps,gaps,
     active.stream().filter(r->!r.gaps().isEmpty()&&r.radius().equals("DENTRO")).count(),
     active.stream().filter(r->!r.gaps().isEmpty()&&r.radius().equals("INDETERMINADO")).count());
   }).toList();
  }
 }
 public static Report inspect(NationalTollCatalog.Catalog catalog,LocalDate day){
  var rows=new ArrayList<Row>();
  for(var original:catalog.tolls()){
   var t=original.at(day);
   var gaps=new ArrayList<String>();boolean active=TollSemantics.active(t);
   Double lat=coordinate(t.latitude(),90),lon=coordinate(t.longitude(),180),distance=null;
   String location="AUSENTE",radius="INDETERMINADO";
   if(lat!=null&&lon!=null){
    distance=distance(LORENA_LAT,LORENA_LON,lat,lon);
    location=precision(t.latitude())>=4&&precision(t.longitude())>=4?"DETALHADA":"ARREDONDADA";
    // Rounded coordinates cannot reliably exclude a record at the radius boundary.
    if(location.equals("DETALHADA"))radius=distance<=RADIUS_KM?"DENTRO":"FORA";
   }
   if(active&&TollSemantics.kind(t)!=TollSemantics.Kind.NON_CHARGE){
    if(!TollSemantics.confirmedActive(t))gaps.add("STATUS_PENDENTE");
    if(!location.equals("DETALHADA"))gaps.add("LOCALIZACAO_"+location);
    if(!t.carExempt()&&t.verifiedTariff(1,day)==null)
     gaps.add(t.carTariff()==null?"TARIFA_AUTOMOVEL_AUSENTE":"TARIFA_AUTOMOVEL_NAO_VERIFICADA");
    if(TollSemantics.kind(t)==TollSemantics.Kind.FREE_FLOW&&!FixedFreeFlowRules.hasFixedRule(t))
     gaps.add("REGRA_FREE_FLOW_PENDENTE");
    if(ChatGptTollLessons.blocksFixedCharge(t))gaps.add(ArtespFreeFlowTables.sectionReference(t,day).isPresent()
     ?"ACESSOS_TRECHO_PENDENTES":"TARIFA_TRECHO_DIVERGENTE");
    String direction=NationalPlazaCatalog.norm(t.direction()).replace('_',' ');
    if(!Set.of("crescente","decrescente","ambos","both","dois sentidos","crescente decrescente",
      "decrescente crescente","crescente e decrescente","decrescente e crescente").contains(direction))
     gaps.add("SENTIDO_PENDENTE");
   }
   rows.add(new Row(t,location,radius,distance,gaps));
  }
  return new Report(rows);
 }
 private static Double coordinate(String raw,double limit){
  try{double v=Double.parseDouble(raw.replace(',','.'));return Double.isFinite(v)&&Math.abs(v)<=limit?v:null;}
  catch(RuntimeException e){return null;}
 }
 private static int precision(String s){int i=Math.max(s.lastIndexOf('.'),s.lastIndexOf(','));return i<0?0:s.length()-i-1;}
 private static double distance(double a,double b,double c,double d){
  double x=Math.toRadians(a),y=Math.toRadians(c),dl=y-x,dn=Math.toRadians(d-b);
  double h=Math.pow(Math.sin(dl/2),2)+Math.cos(x)*Math.cos(y)*Math.pow(Math.sin(dn/2),2);
  return 12742.0176*Math.asin(Math.min(1,Math.sqrt(h)));
 }
}
