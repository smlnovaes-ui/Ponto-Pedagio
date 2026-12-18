package br.com.pontopedagio.core;

import java.time.LocalDate;
import java.util.*;

/** Deterministic quality audit for the offline national catalog. */
public final class NationalCatalogQuality {
 private NationalCatalogQuality(){}

 public enum Severity { INFO, WARNING, BLOCKER }
 public enum IssueKind {
  MISSING_COORDINATE, INVALID_COORDINATE, MISSING_CAR_TARIFF,
  OUT_OF_DATE_TARIFF, DUPLICATE_CANDIDATE, FREE_FLOW_RULE_PENDING,
  NON_CHARGE_RECORD, CAR_EXEMPTION, CONFLICTING_CAR_RULE
 }

 public record Issue(Severity severity,IssueKind kind,String tollId,String detail){
  public Issue{
   Objects.requireNonNull(severity);Objects.requireNonNull(kind);
   tollId=tollId==null?"":tollId.strip();detail=detail==null?"":detail.strip();
  }
 }

 public record StateCoverage(String uf,int records,int physical,int freeFlow,int nonCharge,int coordinates,int carTariffs,int carExemptions,int currentCarTariffs,int officialRecords){
  public StateCoverage{
   uf=uf==null?"":uf.strip().toUpperCase(Locale.ROOT);
   if(records<0||physical<0||freeFlow<0||nonCharge<0||coordinates<0||carTariffs<0||carExemptions<0||currentCarTariffs<0||officialRecords<0||
    physical+freeFlow+nonCharge!=records||coordinates>records||carTariffs+carExemptions>physical||currentCarTariffs>carTariffs||officialRecords>records)
    throw new IllegalArgumentException("cobertura estadual inválida");
  }
  public int missingCoordinates(){return records-coordinates;}
  public int missingCarTariffs(){return physical-carTariffs-carExemptions;}
 }

 public record Report(LocalDate onDate,int records,int physical,int freeFlow,int nonCharge,int coordinates,int carTariffs,int carExemptions,int currentCarTariffs,int officialRecords,int duplicateCandidates,Map<String,StateCoverage> states,List<Issue> issues){
  public Report{
   Objects.requireNonNull(onDate);
   if(records<0||physical<0||freeFlow<0||nonCharge<0||coordinates<0||carTariffs<0||carExemptions<0||currentCarTariffs<0||officialRecords<0||duplicateCandidates<0||
    physical+freeFlow+nonCharge!=records||coordinates>records||carTariffs+carExemptions>physical||currentCarTariffs>carTariffs||officialRecords>records)
    throw new IllegalArgumentException("relatório inválido");
   Map<String,StateCoverage> ordered=new TreeMap<>();
   if(states!=null)ordered.putAll(states);
   states=Collections.unmodifiableMap(ordered);
   issues=List.copyOf(issues==null?List.of():issues);
  }
  public long blockers(){return issues.stream().filter(i->i.severity()==Severity.BLOCKER).count();}
  public long warnings(){return issues.stream().filter(i->i.severity()==Severity.WARNING).count();}
  public Optional<StateCoverage> state(String uf){
   return Optional.ofNullable(states.get(uf==null?"":uf.strip().toUpperCase(Locale.ROOT)));
  }
  public String summary(){
   return records+" registros; "+physical+" praças físicas; "+freeFlow+" regras/pórticos Free Flow; "+nonCharge+" validador(es) técnico(s); "+
    currentCarTariffs+" tarifas atuais e "+carExemptions+" isenção(ões) de automóvel; "+blockers()+" pendência(s) bloqueante(s); "+
    duplicateCandidates+" possível(is) duplicidade(s).";
  }
 }

 public record RadiusStatus(int recordsWithinRadius,int blockersWithinRadius,int blockersOutsideRadius,int blockersWithoutCoordinates){
  public RadiusStatus{
   if(recordsWithinRadius<0||blockersWithinRadius<0||blockersOutsideRadius<0||blockersWithoutCoordinates<0)
    throw new IllegalArgumentException("diagnóstico geográfico inválido");
  }
  public int blockers(){return blockersWithinRadius+blockersOutsideRadius+blockersWithoutCoordinates;}
 }

 private enum CoordinateState { VALID, MISSING, INVALID }
 private static final int DUPLICATE_KM_TOLERANCE_METERS=3000;

 public static Report inspect(NationalTollCatalog.Catalog catalog,LocalDate day){
  Objects.requireNonNull(catalog);Objects.requireNonNull(day);
  List<Issue> issues=new ArrayList<>();
  Map<String,Tally> tallies=new TreeMap<>();
  Map<String,List<NationalTollCatalog.Toll>> duplicateGroups=new LinkedHashMap<>();
  int records=0,physical=0,freeFlow=0,nonCharge=0,coordinates=0,carTariffs=0,carExemptions=0,currentCarTariffs=0,officialRecords=0;

  for(NationalTollCatalog.Toll original:catalog.tolls()){
   var toll=original.at(day);
   records++;
   String uf=toll.uf().isBlank()?"??":toll.uf();
   Tally tally=tallies.computeIfAbsent(uf,ignored->new Tally());
   tally.records++;
   TollSemantics.Kind kind=TollSemantics.kind(toll);
   boolean isFree=kind==TollSemantics.Kind.FREE_FLOW;
   if(isFree){freeFlow++;tally.freeFlow++;}
   else if(kind==TollSemantics.Kind.NON_CHARGE){nonCharge++;tally.nonCharge++;}
   else{physical++;tally.physical++;}
   if(official(toll)){officialRecords++;tally.officialRecords++;}

   CoordinateState coordinate=coordinateState(toll);
   if(coordinate==CoordinateState.VALID){coordinates++;tally.coordinates++;}
   else issues.add(new Issue(Severity.WARNING,
    coordinate==CoordinateState.MISSING?IssueKind.MISSING_COORDINATE:IssueKind.INVALID_COORDINATE,
    toll.id(),describe(toll)));

   if(isFree){
    issues.add(new Issue(Severity.INFO,IssueKind.FREE_FLOW_RULE_PENDING,toll.id(),
     describe(toll)+" — cobrança precisa de regra de entrada/saída antes de entrar em total fixo."));
    continue;
   }

   if(kind==TollSemantics.Kind.NON_CHARGE){
    issues.add(new Issue(Severity.INFO,IssueKind.NON_CHARGE_RECORD,toll.id(),
     describe(toll)+(toll.type().startsWith("Ponto a Ponto")?" — modalidade opcional; não somada à tarifa integral.":" — registro técnico não tarifável; excluído do total da rota.")));
    continue;
   }

   boolean hasCarTariff=toll.carTariff()!=null,carExempt=toll.carExempt();
   if(hasCarTariff){carTariffs++;tally.carTariffs++;}
   if(carExempt&&!hasCarTariff){
    carExemptions++;tally.carExemptions++;
    issues.add(new Issue(Severity.INFO,IssueKind.CAR_EXEMPTION,toll.id(),describe(toll)+" — automóvel com passagem livre de cobrança."));
   }
   if(TollSemantics.active(toll)){
    if(hasCarTariff&&carExempt){
     issues.add(new Issue(Severity.BLOCKER,IssueKind.CONFLICTING_CAR_RULE,toll.id(),describe(toll)+" — tarifa e isenção de automóvel coexistem."));
    }else if(!toll.carChargeResolved()){
     issues.add(new Issue(Severity.BLOCKER,IssueKind.MISSING_CAR_TARIFF,toll.id(),describe(toll)));
    }else if(toll.carExempt()){
     // Isenção operacional é uma resolução explícita, mas não é contabilizada como tarifa monetária.
    }else if(current(toll,day)){currentCarTariffs++;tally.currentCarTariffs++;}
    else issues.add(new Issue(Severity.BLOCKER,IssueKind.OUT_OF_DATE_TARIFF,toll.id(),describe(toll)));
    duplicateGroups.computeIfAbsent(duplicateKey(toll),ignored->new ArrayList<>()).add(toll);
   }
  }

  int duplicateCandidates=0;
  for(List<NationalTollCatalog.Toll> group:duplicateGroups.values()){
   group.sort(Comparator.comparingInt(NationalTollCatalog.Toll::kmMeters).thenComparing(NationalTollCatalog.Toll::id));
   for(int i=0;i<group.size();i++)for(int j=i+1;j<group.size();j++){
    NationalTollCatalog.Toll a=group.get(i),b=group.get(j);
    if(b.kmMeters()-a.kmMeters()>DUPLICATE_KM_TOLERANCE_METERS)break;
    if(!compatibleDirection(a.direction(),b.direction()))continue;
    duplicateCandidates++;
    String detail="Possível duplicidade: "+describe(a)+" ↔ "+describe(b);
    issues.add(new Issue(Severity.WARNING,IssueKind.DUPLICATE_CANDIDATE,a.id(),detail));
    issues.add(new Issue(Severity.WARNING,IssueKind.DUPLICATE_CANDIDATE,b.id(),detail));
   }
  }

  Map<String,StateCoverage> states=new TreeMap<>();
  for(var entry:tallies.entrySet()){
   Tally t=entry.getValue();
   states.put(entry.getKey(),new StateCoverage(entry.getKey(),t.records,t.physical,t.freeFlow,t.nonCharge,t.coordinates,t.carTariffs,t.carExemptions,t.currentCarTariffs,t.officialRecords));
  }
  return new Report(day,records,physical,freeFlow,nonCharge,coordinates,carTariffs,carExemptions,currentCarTariffs,officialRecords,duplicateCandidates,states,issues);
 }

 public static boolean freeFlow(NationalTollCatalog.Toll toll){
  return TollSemantics.kind(toll)==TollSemantics.Kind.FREE_FLOW;
 }
 public static boolean nonCharge(NationalTollCatalog.Toll toll){return TollSemantics.kind(toll)==TollSemantics.Kind.NON_CHARGE;}
 public static boolean current(NationalTollCatalog.Toll toll,LocalDate day){
  if(toll.carTariff()==null)return false;
  return (toll.validFrom()==null||!toll.validFrom().isAfter(day))&&(toll.validTo()==null||!toll.validTo().isBefore(day));
 }

 private static boolean official(NationalTollCatalog.Toll toll){
  return switch(toll.sourceKind()){
   case OFFICIAL_ANTT,OFFICIAL_STATE,OFFICIAL_OPERATOR -> true;
   case AUXILIARY,USER -> false;
  };
 }
 public static RadiusStatus radiusStatus(NationalTollCatalog.Catalog catalog,LocalDate day,double latitude,double longitude,double radiusKm){
  Objects.requireNonNull(catalog);Objects.requireNonNull(day);
  if(!Double.isFinite(latitude)||latitude<-90||latitude>90||!Double.isFinite(longitude)||longitude<-180||longitude>180||
   !Double.isFinite(radiusKm)||radiusKm<0)throw new IllegalArgumentException("centro ou raio inválido");
  Report report=inspect(catalog,day);
  Set<String> blockerIds=new HashSet<>();
  for(Issue issue:report.issues())if(issue.severity()==Severity.BLOCKER)blockerIds.add(issue.tollId());
  int recordsWithin=0,inside=0,outside=0,without=0;
  for(var toll:catalog.tolls()){
   Double lat=coordinate(toll.latitude(),true),lon=coordinate(toll.longitude(),false);
   if(lat!=null&&lon!=null&&greatCircleKm(latitude,longitude,lat,lon)<=radiusKm)recordsWithin++;
   if(!blockerIds.contains(toll.id()))continue;
   if(lat==null||lon==null)without++;
   else if(greatCircleKm(latitude,longitude,lat,lon)<=radiusKm)inside++;
   else outside++;
  }
  return new RadiusStatus(recordsWithin,inside,outside,without);
 }
 private static CoordinateState coordinateState(NationalTollCatalog.Toll toll){
  boolean latitude=toll.latitude()!=null&&!toll.latitude().isBlank();
  boolean longitude=toll.longitude()!=null&&!toll.longitude().isBlank();
  if(!latitude&&!longitude)return CoordinateState.MISSING;
  if(!latitude||!longitude)return CoordinateState.INVALID;
  try{
   double lat=Double.parseDouble(toll.latitude().replace(',','.'));
   double lon=Double.parseDouble(toll.longitude().replace(',','.'));
   return Double.isFinite(lat)&&Double.isFinite(lon)&&lat>=-90&&lat<=90&&lon>=-180&&lon<=180?CoordinateState.VALID:CoordinateState.INVALID;
  }catch(NumberFormatException ignored){return CoordinateState.INVALID;}
 }
 private static String duplicateKey(NationalTollCatalog.Toll toll){
  return NationalPlazaCatalog.norm(toll.name())+"|"+toll.road()+"|"+toll.uf()+"|"+NationalPlazaCatalog.norm(toll.municipality());
 }
 private static boolean compatibleDirection(String a,String b){
  String left=NationalPlazaCatalog.norm(a),right=NationalPlazaCatalog.norm(b);
  if(left.isBlank()||right.isBlank()||left.equals(right))return true;
  return left.contains("ambos")||right.contains("ambos")||left.contains("crescente_decrescente")||right.contains("crescente_decrescente");
 }
 private static String describe(NationalTollCatalog.Toll toll){
  return toll.name()+" | "+toll.road()+"/"+toll.uf()+" km "+String.format(Locale.ROOT,"%.3f",toll.kmMeters()/1000d);
 }
 private static Double coordinate(String raw,boolean latitude){
  if(raw==null||raw.isBlank())return null;
  try{
   double value=Double.parseDouble(raw.replace(',','.'));
   if(!Double.isFinite(value)||(latitude&&(value<-90||value>90))||(!latitude&&(value<-180||value>180)))return null;
   return value;
  }catch(NumberFormatException ignored){return null;}
 }
 private static double greatCircleKm(double latitudeA,double longitudeA,double latitudeB,double longitudeB){
  double latA=Math.toRadians(latitudeA),latB=Math.toRadians(latitudeB);
  double dLat=latB-latA,dLon=Math.toRadians(longitudeB-longitudeA);
  double haversine=Math.sin(dLat/2d)*Math.sin(dLat/2d)+Math.cos(latA)*Math.cos(latB)*Math.sin(dLon/2d)*Math.sin(dLon/2d);
  return 6371.0088d*2d*Math.asin(Math.min(1d,Math.sqrt(haversine)));
 }
 private static final class Tally{
  int records,physical,freeFlow,nonCharge,coordinates,carTariffs,carExemptions,currentCarTariffs,officialRecords;
 }
}
