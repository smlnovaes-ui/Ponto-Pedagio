package br.com.pontopedagio.core;

import java.time.LocalDate;
import java.util.*;

/** Deterministic quality audit for the offline national catalog. */
public final class NationalCatalogQuality {
 private NationalCatalogQuality(){}

 public enum Severity { INFO, WARNING, BLOCKER }
 public enum IssueKind {
  MISSING_COORDINATE, INVALID_COORDINATE, MISSING_CAR_TARIFF,
  OUT_OF_DATE_TARIFF, DUPLICATE_CANDIDATE, FREE_FLOW_RULE_PENDING
 }

 public record Issue(Severity severity,IssueKind kind,String tollId,String detail){
  public Issue{
   Objects.requireNonNull(severity);Objects.requireNonNull(kind);
   tollId=tollId==null?"":tollId.strip();detail=detail==null?"":detail.strip();
  }
 }

 public record StateCoverage(String uf,int records,int physical,int freeFlow,int coordinates,int carTariffs,int currentCarTariffs,int officialRecords){
  public StateCoverage{
   uf=uf==null?"":uf.strip().toUpperCase(Locale.ROOT);
   if(records<0||physical<0||freeFlow<0||coordinates<0||carTariffs<0||currentCarTariffs<0||officialRecords<0||
    physical+freeFlow!=records||coordinates>records||carTariffs>physical||currentCarTariffs>carTariffs||officialRecords>records)
    throw new IllegalArgumentException("cobertura estadual inválida");
  }
  public int missingCoordinates(){return records-coordinates;}
  public int missingCarTariffs(){return physical-carTariffs;}
 }

 public record Report(LocalDate onDate,int records,int physical,int freeFlow,int coordinates,int carTariffs,int currentCarTariffs,int officialRecords,int duplicateCandidates,Map<String,StateCoverage> states,List<Issue> issues){
  public Report{
   Objects.requireNonNull(onDate);
   if(records<0||physical<0||freeFlow<0||coordinates<0||carTariffs<0||currentCarTariffs<0||officialRecords<0||duplicateCandidates<0||
    physical+freeFlow!=records||coordinates>records||carTariffs>physical||currentCarTariffs>carTariffs||officialRecords>records)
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
   return records+" registros; "+physical+" praças físicas; "+freeFlow+" pórticos Free Flow; "+
    currentCarTariffs+" tarifas atuais de automóvel; "+blockers()+" pendência(s) bloqueante(s); "+
    duplicateCandidates+" possível(is) duplicidade(s).";
  }
 }

 private enum CoordinateState { VALID, MISSING, INVALID }
 private static final int DUPLICATE_KM_TOLERANCE_METERS=3000;

 public static Report inspect(NationalTollCatalog.Catalog catalog,LocalDate day){
  Objects.requireNonNull(catalog);Objects.requireNonNull(day);
  List<Issue> issues=new ArrayList<>();
  Map<String,Tally> tallies=new TreeMap<>();
  Map<String,List<NationalTollCatalog.Toll>> duplicateGroups=new LinkedHashMap<>();
  int records=0,physical=0,freeFlow=0,coordinates=0,carTariffs=0,currentCarTariffs=0,officialRecords=0;

  for(NationalTollCatalog.Toll toll:catalog.tolls()){
   records++;
   String uf=toll.uf().isBlank()?"??":toll.uf();
   Tally tally=tallies.computeIfAbsent(uf,ignored->new Tally());
   tally.records++;
   boolean isFree=freeFlow(toll);
   if(isFree){freeFlow++;tally.freeFlow++;}else{physical++;tally.physical++;}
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

   if(toll.carTariff()!=null){carTariffs++;tally.carTariffs++;}
   if(active(toll)){
    if(toll.carTariff()==null){
     issues.add(new Issue(Severity.BLOCKER,IssueKind.MISSING_CAR_TARIFF,toll.id(),describe(toll)));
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
   states.put(entry.getKey(),new StateCoverage(entry.getKey(),t.records,t.physical,t.freeFlow,t.coordinates,t.carTariffs,t.currentCarTariffs,t.officialRecords));
  }
  return new Report(day,records,physical,freeFlow,coordinates,carTariffs,currentCarTariffs,officialRecords,duplicateCandidates,states,issues);
 }

 public static boolean freeFlow(NationalTollCatalog.Toll toll){
  String type=NationalPlazaCatalog.norm(toll.type());
  return type.contains("free_flow")||type.contains("fluxo_livre")||type.contains("livre_passagem");
 }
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
 private static boolean active(NationalTollCatalog.Toll toll){
  String status=NationalPlazaCatalog.norm(toll.status());
  return !(status.contains("inativ")||status.contains("desativ")||status.contains("encerr")||status.contains("suspens"));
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
 private static final class Tally{
  int records,physical,freeFlow,coordinates,carTariffs,currentCarTariffs,officialRecords;
 }
}
