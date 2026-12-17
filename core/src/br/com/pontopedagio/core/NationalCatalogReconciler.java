package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Concilia divergências determinísticas do inventário antes da auditoria.
 * Nenhuma tarifa é estimada: valores continuam vindo das fontes recebidas.
 */
public final class NationalCatalogReconciler {
 private NationalCatalogReconciler(){}

 private static final Pattern ROAD=Pattern.compile("^[A-Z]{2}-([0-9]{1,3})$");

 public record Result(
  NationalTollCatalog.Catalog catalog,
  int freeFlowReclassified,
  int nonChargeReclassified,
  int inactivated,
  int aliasesMerged,
  int carExemptions
 ){
  public Result{
   Objects.requireNonNull(catalog);
   if(freeFlowReclassified<0||nonChargeReclassified<0||inactivated<0||aliasesMerged<0||carExemptions<0)
    throw new IllegalArgumentException("contagem de conciliação inválida");
  }
  public String summary(){
   return freeFlowReclassified+" Free Flow reclassificado(s), "+nonChargeReclassified+" validador(es) não tarifável(is), "+
    inactivated+" registro(s) histórico(s), "+aliasesMerged+" alias(es) rodoviário(s) conciliado(s) e "+
    carExemptions+" isenção(ões) de automóvel reconhecida(s)";
  }
 }

 public static Result reconcile(NationalTollCatalog.Catalog catalog,Instant reconciledAt){
  Objects.requireNonNull(catalog);Objects.requireNonNull(reconciledAt);
  int freeFlow=0,nonCharge=0,inactivated=0,exemptions=0;
  List<NationalTollCatalog.Toll> normalized=new ArrayList<>();
  for(var toll:catalog.tolls()){
   // ANTT lists the two Moreira César directions separately at km 87.
   // The RioSP physical plaza is one site, with one charge per passage.
   if(knownMoreiraAlias(toll)){
    toll=new NationalTollCatalog.Toll(toll.id(),"Moreira César",toll.concession(),toll.road(),toll.uf(),toll.municipality(),
     86900,toll.latitude(),toll.longitude(),toll.regulator(),"Crescente e Decrescente",toll.type(),toll.status(),
     toll.tariffs(),toll.validFrom(),toll.validTo(),toll.sourceKind(),toll.sourceUrl(),toll.retrievedAt());
   }
   TollSemantics.Kind before=kindFromStoredType(toll.type());
   TollSemantics.Kind after=TollSemantics.kind(toll);
   if(after==TollSemantics.Kind.FREE_FLOW&&before!=after)freeFlow++;
   if(after==TollSemantics.Kind.NON_CHARGE&&before!=after)nonCharge++;
   String status=TollSemantics.normalizedStatus(toll);
   if(!status.equals(toll.status())&&!TollSemantics.active(toll))inactivated++;
   Map<String,BigDecimal> tariffs=new LinkedHashMap<>(toll.tariffs());
   String sourceUrl=toll.sourceUrl();
   if(TollSemantics.isTrairaoCarExemption(toll)&&toll.carTariff()==null&&!TollSemantics.carExempt(toll)){
    tariffs.put(TollSemantics.CAR_EXEMPTION_MARKER,BigDecimal.ZERO);
    sourceUrl=join(sourceUrl,TollSemantics.TRAIRAO_EXEMPTION_SOURCE_URL);
    exemptions++;
   }
   normalized.add(copy(toll,toll.id(),toll.name(),toll.concession(),toll.road(),toll.uf(),toll.municipality(),
    toll.kmMeters(),toll.latitude(),toll.longitude(),toll.regulator(),toll.direction(),
    TollSemantics.normalizedType(toll.name(),toll.type()),status,tariffs,toll.validFrom(),toll.validTo(),
    toll.sourceKind(),sourceUrl,toll.retrievedAt()));
  }

  Map<String,NationalTollCatalog.Toll> byAlias=new LinkedHashMap<>();
  int aliases=0;
  for(var toll:normalized){
   String key=aliasKey(toll);
   var previous=byAlias.get(key);
   if(previous==null)byAlias.put(key,toll);
   else{byAlias.put(key,mergeAlias(previous,toll,reconciledAt));aliases++;}
  }
  Set<String> ufs=new LinkedHashSet<>();byAlias.values().forEach(t->ufs.add(t.uf()));
  var reconciled=new NationalTollCatalog.Catalog(new ArrayList<>(byAlias.values()),reconciledAt,catalog.rejected(),ufs);
  return new Result(reconciled,freeFlow,nonCharge,inactivated,aliases,exemptions);
 }

 private static NationalTollCatalog.Toll mergeAlias(NationalTollCatalog.Toll a,NationalTollCatalog.Toll b,Instant at){
  NationalTollCatalog.Toll metadata=preferredMetadata(a,b);
  NationalTollCatalog.Toll other=metadata==a?b:a;
  NationalTollCatalog.Toll tariffOwner=tariffOwner(a,b);
  if(a.carTariff()!=null&&b.carTariff()!=null&&a.carTariff().compareTo(b.carTariff())!=0)
   throw new IllegalArgumentException("alias com tarifas de automóvel conflitantes: "+a.id()+" ↔ "+b.id());
  if((a.carTariff()!=null&&b.carExempt())||(b.carTariff()!=null&&a.carExempt()))
   throw new IllegalArgumentException("alias mistura tarifa e isenção de automóvel: "+a.id()+" ↔ "+b.id());
  Map<String,BigDecimal> tariffs=new LinkedHashMap<>();
  NationalTollCatalog.Toll first=tariffOwner==a?b:a;
  tariffs.putAll(first.tariffs());tariffs.putAll(tariffOwner.tariffs());

  TollSemantics.Kind kind=strongerKind(TollSemantics.kind(a),TollSemantics.kind(b));
  String type=switch(kind){
   case FREE_FLOW -> "Free Flow";
   case NON_CHARGE -> "Validador técnico — não tarifável";
   case PHYSICAL -> TollSemantics.normalizedType(metadata.name(),metadata.type());
  };
  String status=TollSemantics.normalizedStatus(metadata);
  String latitude=coordinate(metadata.latitude(),other.latitude(),true);
  String longitude=coordinate(metadata.longitude(),other.longitude(),false);
  LocalDate validFrom=tariffOwner.hasTariff()||TollSemantics.carExempt(tariffOwner)?tariffOwner.validFrom():metadata.validFrom();
  LocalDate validTo=tariffOwner.hasTariff()||TollSemantics.carExempt(tariffOwner)?tariffOwner.validTo():metadata.validTo();
  String id=NationalTollCatalog.identity(metadata);
  return copy(metadata,id,metadata.name(),metadata.concession(),metadata.road(),metadata.uf(),metadata.municipality(),
   metadata.kmMeters(),latitude,longitude,prefer(metadata.regulator(),other.regulator()),prefer(metadata.direction(),other.direction()),
   type,status,tariffs,validFrom,validTo,
   tariffOwner.hasTariff()||tariffOwner.carExempt()?tariffOwner.sourceKind():higher(a.sourceKind(),b.sourceKind()),
   join(a.sourceUrl(),b.sourceUrl()),tariffOwner.retrievedAt());
 }

 private static NationalTollCatalog.Toll tariffOwner(NationalTollCatalog.Toll a,NationalTollCatalog.Toll b){
  boolean aResolved=a.carTariff()!=null||TollSemantics.carExempt(a);
  boolean bResolved=b.carTariff()!=null||TollSemantics.carExempt(b);
  if(aResolved!=bResolved)return bResolved?b:a;
  if(a.validFrom()!=null&&b.validFrom()!=null&&!a.validFrom().equals(b.validFrom()))return b.validFrom().isAfter(a.validFrom())?b:a;
  int aRank=sourceRank(a.sourceKind()),bRank=sourceRank(b.sourceKind());
  if(aRank!=bRank)return bRank>aRank?b:a;
  return stableKey(b).compareTo(stableKey(a))>0?b:a;
 }
 private static NationalTollCatalog.Toll preferredMetadata(NationalTollCatalog.Toll a,NationalTollCatalog.Toll b){
  int aScore=metadataScore(a),bScore=metadataScore(b);
  if(aScore!=bScore)return bScore>aScore?b:a;
  return stableKey(b).compareTo(stableKey(a))>0?b:a;
 }
 private static int metadataScore(NationalTollCatalog.Toll toll){
  int score=sourceRank(toll.sourceKind())*100;
  String source=toll.sourceUrl().toLowerCase(Locale.ROOT);
  if(source.contains("dados.antt.gov.br"))score+=20;
  if(knownValinhosAlias(toll)&&toll.kmMeters()==81_000)score+=10;
  if(toll.road().startsWith(toll.uf()+"-"))score+=5;
  if(validCoordinate(toll.latitude(),true)&&validCoordinate(toll.longitude(),false))score++;
  return score;
 }
 private static String stableKey(NationalTollCatalog.Toll toll){return toll.id()+"|"+toll.road()+"|"+toll.sourceUrl();}

 private static TollSemantics.Kind strongerKind(TollSemantics.Kind a,TollSemantics.Kind b){
  if(a==TollSemantics.Kind.NON_CHARGE||b==TollSemantics.Kind.NON_CHARGE)return TollSemantics.Kind.NON_CHARGE;
  if(a==TollSemantics.Kind.FREE_FLOW||b==TollSemantics.Kind.FREE_FLOW)return TollSemantics.Kind.FREE_FLOW;
  return TollSemantics.Kind.PHYSICAL;
 }

 private static TollSemantics.Kind kindFromStoredType(String type){
  String normalized=NationalPlazaCatalog.norm(type);
  if(normalized.contains("validador")||normalized.contains("nao_tarifavel"))return TollSemantics.Kind.NON_CHARGE;
  if(normalized.contains("free_flow")||normalized.contains("freeflow")||normalized.contains("fluxo_livre")||normalized.contains("livre_passagem"))return TollSemantics.Kind.FREE_FLOW;
  return TollSemantics.Kind.PHYSICAL;
 }

 private static String aliasKey(NationalTollCatalog.Toll toll){
  if(knownValinhosAlias(toll))return "KNOWN|SP-330|SP|valinhos|valinhos";
  Matcher road=ROAD.matcher(toll.road());
  String roadKey=toll.road();
  if(road.matches()){
   String prefix=toll.road().substring(0,2);
   if(prefix.equals("BR")||prefix.equals(toll.uf()))roadKey="BR_OR_"+toll.uf()+"-"+road.group(1);
  }
  return roadKey+"|"+toll.uf()+"|"+toll.kmMeters()+"|"+NationalPlazaCatalog.norm(toll.name())+"|"+
   NationalPlazaCatalog.norm(toll.municipality());
 }
 private static boolean knownValinhosAlias(NationalTollCatalog.Toll toll){
  // Inventário legado alterna km 81/82; a operadora publica a praça no km 81:
  // https://www.autoban.com.br/tarifas
  return toll.uf().equals("SP")&&toll.road().equals("SP-330")&&
   (toll.kmMeters()==81_000||toll.kmMeters()==82_000)&&
   NationalPlazaCatalog.norm(toll.name()).equals("valinhos")&&
   NationalPlazaCatalog.norm(toll.municipality()).equals("valinhos")&&
   NationalPlazaCatalog.norm(toll.concession()).contains("autoban");
 }
 private static boolean knownMoreiraAlias(NationalTollCatalog.Toll t){
  String name=NationalPlazaCatalog.norm(t.name()),concession=NationalPlazaCatalog.norm(t.concession()).replace("_","");
  return t.uf().equals("SP")&&t.road().equals("BR-116")&&(t.kmMeters()==87000||t.kmMeters()==86900)&&
   Set.of("moreira_cesar","moreira_cesar_norte","moreira_cesar_sul").contains(name)&&
   concession.endsWith("riosp")&&NationalPlazaCatalog.norm(t.municipality()).equals("pindamonhangaba");
 }

 private static String coordinate(String preferred,String fallback,boolean latitude){
  return validCoordinate(preferred,latitude)?preferred:validCoordinate(fallback,latitude)?fallback:prefer(preferred,fallback);
 }
 private static boolean validCoordinate(String raw,boolean latitude){
  if(raw==null||raw.isBlank())return false;
  try{
   double value=Double.parseDouble(raw.replace(',','.'));
   return Double.isFinite(value)&&(latitude?value>=-90&&value<=90:value>=-180&&value<=180);
  }catch(NumberFormatException ignored){return false;}
 }
 private static int sourceRank(NationalTollCatalog.SourceKind kind){
  return switch(kind){
   case OFFICIAL_ANTT -> 5;
   case OFFICIAL_STATE -> 4;
   case OFFICIAL_OPERATOR -> 3;
   case USER -> 2;
   case AUXILIARY -> 1;
  };
 }
 private static NationalTollCatalog.SourceKind higher(NationalTollCatalog.SourceKind a,NationalTollCatalog.SourceKind b){return sourceRank(b)>sourceRank(a)?b:a;}
 private static String prefer(String preferred,String fallback){return preferred==null||preferred.isBlank()?fallback:preferred;}
 private static String join(String a,String b){
  if(a==null||a.isBlank())return b==null?"":b;
  if(b==null||b.isBlank()||a.contains(b))return a;
  return a+" | "+b;
 }
 private static NationalTollCatalog.Toll copy(NationalTollCatalog.Toll original,String id,String name,String concession,String road,String uf,
  String municipality,int km,String latitude,String longitude,String regulator,String direction,String type,String status,
  Map<String,BigDecimal> tariffs,LocalDate validFrom,LocalDate validTo,NationalTollCatalog.SourceKind sourceKind,String sourceUrl,Instant at){
  return new NationalTollCatalog.Toll(id,name,concession,road,uf,municipality,km,latitude,longitude,regulator,direction,type,status,
   tariffs,validFrom,validTo,sourceKind,sourceUrl,at);
 }
}
