package br.com.pontopedagio.core;

import java.time.Instant;
import java.util.*;

/** Validação, combinação e diff do catálogo nacional antes da gravação local. */
public final class NationalCatalogSync {
 private NationalCatalogSync(){}

 public enum Format { PEDAGIO_INFO, TERASERV, ANTT }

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
 public record Result(boolean accepted,NationalTollCatalog.Catalog catalog,Diff diff,List<Attempt> attempts,String message){
  public Result{attempts=List.copyOf(attempts);}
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
    };
    if(result.catalog().tolls().isEmpty())throw new IllegalArgumentException("fonte sem praças");
    if(result.rejected()>Math.max(5,result.rawRows()/10))throw new IllegalArgumentException("muitas linhas rejeitadas");
    parsed.add(result.catalog());
    attempts.add(new Attempt(payload.id(),payload.url(),true,result.catalog().tolls().size(),result.rejected(),""));
   }catch(RuntimeException ex){
    attempts.add(new Attempt(payload.id(),payload.url(),false,0,0,ex.getMessage()==null?ex.getClass().getSimpleName():ex.getMessage()));
   }
  }
  if(parsed.isEmpty()){
   return new Result(false,previous,new Diff(0,0,0),attempts,"Nenhuma fonte nacional válida; base anterior preservada.");
  }
  var merged=NationalTollCatalog.merge(parsed,now);
  if(merged.tolls().isEmpty())return new Result(false,previous,new Diff(0,0,0),attempts,"Catálogo vazio; base anterior preservada.");
  if(previous!=null&&!previous.tolls().isEmpty()&&merged.tolls().size()<Math.max(20,Math.floor(previous.tolls().size()*0.8))){
   return new Result(false,previous,new Diff(0,0,0),attempts,"Redução abrupta de registros; base anterior preservada.");
  }
  Diff diff=diff(previous,merged);
  String coverage=merged.nationalCoverage()?"cobertura das 27 UFs":"cobertura parcial: "+merged.coveredUfs().size()+"/27 UFs";
  String tariff=merged.withCarTariff()+" tarifas de automóvel de referência";
  return new Result(true,merged,diff,attempts,"Base aceita: "+merged.tolls().size()+" praças, "+tariff+", "+coverage+".");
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
