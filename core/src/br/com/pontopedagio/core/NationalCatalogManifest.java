package br.com.pontopedagio.core;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.*;

/** Versioned, hash-checked audit sidecar for an offline national catalog snapshot. */
public final class NationalCatalogManifest {
 private NationalCatalogManifest(){}
 public static final String HEADER="PONTO_PEDAGIO_MANIFEST_V1";

 public record SourceReceipt(String id,NationalTollCatalog.SourceKind kind,String url,String bodySha256,boolean accepted,int records,String note){
  public SourceReceipt{
   id=id==null?"":id.strip();url=url==null?"":url.strip();bodySha256=bodySha256==null?"":bodySha256.strip().toLowerCase(Locale.ROOT);
   note=note==null?"":note.strip();Objects.requireNonNull(kind);
   if(id.isBlank()||records<0||(!bodySha256.isBlank()&&!bodySha256.matches("[0-9a-f]{64}")))throw new IllegalArgumentException("recibo de fonte inválido");
  }
 }
 public record Snapshot(String version,Instant createdAt,String catalogSha256,int catalogBytes,int records,int carTariffs,int coordinates,int freeFlow,long blockers,List<SourceReceipt> sources){
  public Snapshot{
   version=version==null?"":version.strip();catalogSha256=catalogSha256==null?"":catalogSha256.strip().toLowerCase(Locale.ROOT);
   Objects.requireNonNull(createdAt);sources=List.copyOf(sources==null?List.of():sources);
   if(version.isBlank()||!catalogSha256.matches("[0-9a-f]{64}")||catalogBytes<0||records<0||carTariffs<0||coordinates<0||freeFlow<0||blockers<0)
    throw new IllegalArgumentException("manifesto inválido");
  }
  public String shortSummary(){
   return version+" | "+records+" registros | "+carTariffs+" tarifas de automóvel | "+blockers+" pendência(s) bloqueante(s).";
  }
 }

 public static SourceReceipt receipt(String id,NationalTollCatalog.SourceKind kind,String url,String body,boolean accepted,int records,String note){
  return new SourceReceipt(id,kind,url,sha256(body==null?"":body),accepted,records,note);
 }
 public static Snapshot create(NationalTollCatalog.Catalog catalog,NationalCatalogQuality.Report quality,List<SourceReceipt> sources,Instant now){
  Objects.requireNonNull(catalog);Objects.requireNonNull(quality);Objects.requireNonNull(now);
  String serialized=NationalTollCatalog.encode(catalog);
  byte[] bytes=serialized.getBytes(StandardCharsets.UTF_8);
  return new Snapshot("ponto-rota-v1-"+now.toEpochMilli(),now,sha256(bytes),bytes.length,catalog.tolls().size(),
   Math.toIntExact(catalog.withCarTariff()),quality.coordinates(),quality.freeFlow(),quality.blockers(),sources);
 }
 public static boolean matches(Snapshot snapshot,NationalTollCatalog.Catalog catalog){
  if(snapshot==null||catalog==null)return false;
  byte[] bytes=NationalTollCatalog.encode(catalog).getBytes(StandardCharsets.UTF_8);
  return snapshot.catalogBytes()==bytes.length&&snapshot.catalogSha256().equals(sha256(bytes));
 }
 public static String encode(Snapshot snapshot){
  Objects.requireNonNull(snapshot);
  StringBuilder out=new StringBuilder(HEADER).append('\n');
  write(out,List.of(snapshot.version(),snapshot.createdAt().toString(),snapshot.catalogSha256(),Integer.toString(snapshot.catalogBytes()),
   Integer.toString(snapshot.records()),Integer.toString(snapshot.carTariffs()),Integer.toString(snapshot.coordinates()),
   Integer.toString(snapshot.freeFlow()),Long.toString(snapshot.blockers())));
  for(SourceReceipt source:snapshot.sources())write(out,List.of(source.id(),source.kind().name(),source.url(),source.bodySha256(),
   Boolean.toString(source.accepted()),Integer.toString(source.records()),source.note()));
  return out.toString();
 }
 public static Snapshot decode(String encoded){
  if(encoded==null||encoded.length()>1_000_000)throw new IllegalArgumentException("manifesto inválido");
  String[] lines=encoded.split("\\n",-1);
  if(lines.length<2||!HEADER.equals(lines[0]))throw new IllegalArgumentException("manifesto desconhecido");
  List<String> head=read(lines[1],9);
  List<SourceReceipt> sources=new ArrayList<>();
  for(int i=2;i<lines.length;i++)if(!lines[i].isBlank()){
   List<String> row=read(lines[i],7);
   sources.add(new SourceReceipt(row.get(0),NationalTollCatalog.SourceKind.valueOf(row.get(1)),row.get(2),row.get(3),
    Boolean.parseBoolean(row.get(4)),Integer.parseInt(row.get(5)),row.get(6)));
  }
  return new Snapshot(head.get(0),Instant.parse(head.get(1)),head.get(2),Integer.parseInt(head.get(3)),Integer.parseInt(head.get(4)),
   Integer.parseInt(head.get(5)),Integer.parseInt(head.get(6)),Integer.parseInt(head.get(7)),Long.parseLong(head.get(8)),sources);
 }
 public static String sha256(String text){return sha256(text.getBytes(StandardCharsets.UTF_8));}
 public static String sha256(byte[] bytes){
  try{
   byte[] digest=MessageDigest.getInstance("SHA-256").digest(bytes);
   StringBuilder out=new StringBuilder(64);for(byte value:digest)out.append(String.format(Locale.ROOT,"%02x",value&0xff));
   return out.toString();
  }catch(NoSuchAlgorithmException impossible){throw new IllegalStateException(impossible);}
 }
 private static void write(StringBuilder out,List<String> values){
  for(int i=0;i<values.size();i++){if(i>0)out.append('\t');out.append(Base64.getEncoder().encodeToString(values.get(i).getBytes(StandardCharsets.UTF_8)));}
  out.append('\n');
 }
 private static List<String> read(String line,int expected){
  String[] fields=line.split("\\t",-1);if(fields.length!=expected)throw new IllegalArgumentException("linha de manifesto inválida");
  List<String> out=new ArrayList<>();for(String field:fields)out.add(new String(Base64.getDecoder().decode(field),StandardCharsets.UTF_8));
  return out;
 }
}
