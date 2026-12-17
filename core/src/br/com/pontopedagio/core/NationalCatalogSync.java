package br.com.pontopedagio.core;

import java.time.*;
import java.util.*;

/** Validação, combinação e diff do catálogo nacional antes da gravação local. */
public final class NationalCatalogSync {
 private NationalCatalogSync(){}

 public enum Format { PEDAGIO_INFO, TERASERV, ANTT, ANTT_FREE_FLOW }

 public record Payload(String id,NationalTollCatalog.SourceKind kind,String url,String body,Format format){
  public Payload(String id,NationalTollCatalog.SourceKind kind,String url,String body){
   this(id,kind,url,body,kind==NationalTollCatalog.SourceKind.OFFICIAL_ANTT?Format.ANTT:Format.PEDAGIO_INFO);
  }
  public Payload{
   id=id==null?"":id.strip();url=url==null?"":url.strip();Objects.requireNonNull(kind);Objects.requireNonNull(body);
   format=format==null?(kind==NationalTollCatalog.SourceKind.OFFICIAL_ANTT?Format.ANTT:Format.PEDAGIO_INFO):format;
  }
 }
 public record Attempt(String id,String url,boolean accepted,int rows,int rejected,String error){}
 public record Diff(int added,int changed,int removed){}
 public record Result(boolean accepted,NationalTollCatalog.Catalog catalog,Diff diff,NationalCatalogQuality.Report quality,List<Attempt> attempts,String message){
  public Result{
   Objects.requireNonNull(catalog);Objects.requireNonNull(diff);Objects.requireNonNull(quality);
   attempts=List.copyOf(attempts);
  }
 }

 public static Result synchronize(List<Payload> payloads,NationalTollCatalog.Catalog previous,Instant now){
  Objects.requireNonNull(payloads);Objects.requireNonNull(now);
  List<NationalTollCatalog.Catalog> parsed=new ArrayList<>();
  List<Attempt> attempts=new ArrayList<>();
  for(Payload payload:payloads){
   try{
    NationalTollCatalog.ParseResult result=switch(payload.format()){
     case ANTT -> new NationalTollCatalog.ParseResult(
      NationalTollCatalog.fromAntt(NationalPlazaCatalog.parseOfficialSnapshot(payload.body(),now),payload.url()),
      0,0);
     case TERASERV -> NationalTollCatalog.parseTeraserv(payload.body(),now,payload.url());
     case PEDAGIO_INFO -> NationalTollCatalog.parsePedagioInfo(payload.body(),now,payload.url());
     case ANTT_FREE_FLOW -> OfficialFreeFlowCatalog.parse(payload.body(),now);
    };
    NationalTollCatalog.Catalog labelled=withProvenance(result.catalog(),payload,now);
    if(labelled.tolls().isEmpty())throw new IllegalArgumentException("fonte sem praças");
    if(result.rejected()>Math.max(5,result.rawRows()/10))throw new IllegalArgumentException("muitas linhas rejeitadas");
    parsed.add(labelled);
    attempts.add(new Attempt(payload.id(),payload.url(),true,labelled.tolls().size(),result.rejected(),""));
   }catch(RuntimeException ex){
    attempts.add(new Attempt(payload.id(),payload.url(),false,0,0,ex.getMessage()==null?ex.getClass().getSimpleName():ex.getMessage()));
   }
  }
  if(parsed.isEmpty()){
   NationalTollCatalog.Catalog preserved=preserved(previous);
   return new Result(false,preserved,new Diff(0,0,0),quality(preserved,now),attempts,"Nenhuma fonte nacional válida; base anterior preservada.");
  }
  var merged=NationalTollCatalog.merge(parsed,now);
  NationalCatalogReconciler.Result reconciliation;
  try{reconciliation=NationalCatalogReconciler.reconcile(merged,now);}
  catch(RuntimeException ex){
   NationalTollCatalog.Catalog preserved=preserved(previous);
   String detail=ex.getMessage()==null?ex.getClass().getSimpleName():ex.getMessage();
   return new Result(false,preserved,new Diff(0,0,0),quality(preserved,now),attempts,
    "Conciliação nacional rejeitada; base anterior preservada: "+detail);
  }
  merged=reconciliation.catalog();
  if(merged.tolls().isEmpty()){
   NationalTollCatalog.Catalog preserved=preserved(previous);
   return new Result(false,preserved,new Diff(0,0,0),quality(preserved,now),attempts,"Catálogo vazio; base anterior preservada.");
  }
  if(previous!=null&&!previous.tolls().isEmpty()&&merged.tolls().size()<Math.max(20,Math.floor(previous.tolls().size()*0.8))){
   NationalTollCatalog.Catalog preserved=preserved(previous);
   return new Result(false,preserved,new Diff(0,0,0),quality(preserved,now),attempts,"Redução abrupta de registros; base anterior preservada.");
  }
  Diff diff=diff(previous,merged);
  NationalCatalogQuality.Report quality=quality(merged,now);
  String coverage=merged.nationalCoverage()?"cobertura das 27 UFs":"cobertura parcial: "+merged.coveredUfs().size()+"/27 UFs";
  String tariff=merged.withCarTariff()+" tarifas de automóvel de referência";
  return new Result(true,merged,diff,quality,attempts,"Base aceita: "+merged.tolls().size()+" registros, "+tariff+", "+coverage+
   ". Conciliação: "+reconciliation.summary()+". "+quality.summary());
 }

 private static NationalTollCatalog.Catalog withProvenance(NationalTollCatalog.Catalog catalog,Payload payload,Instant now){
  List<NationalTollCatalog.Toll> rows=new ArrayList<>();
  for(var toll:catalog.tolls()){
   NationalTollCatalog.SourceKind kind=sourceRank(payload.kind())>sourceRank(toll.sourceKind())?payload.kind():toll.sourceKind();
   String source=toll.sourceUrl().isBlank()?payload.url():toll.sourceUrl();
   rows.add(new NationalTollCatalog.Toll(toll.id(),toll.name(),toll.concession(),toll.road(),toll.uf(),toll.municipality(),toll.kmMeters(),
    toll.latitude(),toll.longitude(),toll.regulator(),toll.direction(),toll.type(),toll.status(),toll.tariffs(),toll.validFrom(),toll.validTo(),
    kind,source,now));
  }
  return new NationalTollCatalog.Catalog(rows,now,catalog.rejected(),catalog.coveredUfs());
 }
 private static int sourceRank(NationalTollCatalog.SourceKind kind){
  return switch(kind){
   case OFFICIAL_ANTT -> 4;
   case OFFICIAL_STATE -> 3;
   case OFFICIAL_OPERATOR -> 2;
   case USER -> 1;
   case AUXILIARY -> 0;
  };
 }

 private static NationalTollCatalog.Catalog preserved(NationalTollCatalog.Catalog catalog){
  return catalog==null?new NationalTollCatalog.Catalog(List.of(),Instant.EPOCH,0,Set.of()):catalog;
 }
 private static NationalCatalogQuality.Report quality(NationalTollCatalog.Catalog catalog,Instant now){
  return NationalCatalogQuality.inspect(preserved(catalog),now.atZone(ZoneOffset.UTC).toLocalDate());
 }

 public static Diff diff(NationalTollCatalog.Catalog oldCatalog,NationalTollCatalog.Catalog fresh){
  if(oldCatalog==null)return new Diff(fresh.tolls().size(),0,0);
  Map<String,NationalTollCatalog.Toll> old=byId(oldCatalog),now=byId(fresh);
  int added=0,changed=0,removed=0;
  for(String id:now.keySet()){if(!old.containsKey(id))added++;else if(!same(old.get(id),now.get(id)))changed++;}
  for(String id:old.keySet())if(!now.containsKey(id))removed++;
  return new Diff(added,changed,removed);
 }
 private static Map<String,NationalTollCatalog.Toll> byId(NationalTollCatalog.Catalog c){
  Map<String,NationalTollCatalog.Toll> out=new HashMap<>();for(var t:c.tolls())out.put(NationalTollCatalog.identity(t),t);return out;
 }
 private static boolean same(NationalTollCatalog.Toll a,NationalTollCatalog.Toll b){
  return Objects.equals(a.tariffs(),b.tariffs())&&Objects.equals(a.status(),b.status())&&
   Objects.equals(a.direction(),b.direction())&&Objects.equals(a.type(),b.type())&&
   Objects.equals(a.validFrom(),b.validFrom())&&Objects.equals(a.validTo(),b.validTo());
 }
}
