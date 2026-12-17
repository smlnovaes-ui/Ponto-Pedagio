package br.com.pontopedagio.app;

import android.content.Context;
import br.com.pontopedagio.core.NationalCatalogManifest;
import br.com.pontopedagio.core.NationalCatalogQuality;
import br.com.pontopedagio.core.NationalCatalogStorage;
import br.com.pontopedagio.core.NationalCatalogSync;
import br.com.pontopedagio.core.NationalPlazaCatalog;
import br.com.pontopedagio.core.NationalTollCatalog;
import br.com.pontopedagio.core.OfficialFreeFlowCatalog;
import br.com.pontopedagio.core.OfficialRioSpTariffOverlay;
import br.com.pontopedagio.core.OfficialAnchietaImigrantesCatalog;
import java.io.*;
import java.net.*;
import javax.net.ssl.HttpsURLConnection;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;

/**
 * Armazenamento atômico do catálogo nacional no aparelho.
 * A atualização preserva a base anterior, registra as fontes e só publica o novo snapshot após validação.
 */
public final class NationalCatalogRepository {
 public static final String PEDAGIO_INFO_URL="https://pedagio.info/api/tarifas?limit=1000&offset=0";
 public static final String TERASERV_URL="https://www.teraserv.com.br/ferramentas/pedagios/pracas.json";
 public static final String SNAPSHOT_FILE=NationalCatalogStorage.FILE_NAME;
 private static final String SNAPSHOT=SNAPSHOT_FILE;
 private static final int MAX_BYTES=16_000_000;
 private static final Object REFRESH_LOCK=new Object();
 private final Context context;
 public record RefreshReport(boolean accepted,boolean complete,int records,int withTariff,int ufs,int added,int changed,int removed,
  int coordinates,int physical,int freeFlow,long blockingIssues,String version,String message,Instant updatedAt){}

 public NationalCatalogRepository(Context context){this.context=context.getApplicationContext();}

 public NationalTollCatalog.Catalog load(){
  NationalTollCatalog.Catalog downloaded=loadDownloaded();
  return OfficialAnchietaImigrantesCatalog.apply(downloaded.tolls().isEmpty()?loadBundled():downloaded);
 }
 public Optional<NationalCatalogManifest.Snapshot> manifest(){
  return NationalCatalogStorage.loadManifest(new File(context.getFilesDir(),SNAPSHOT).toPath());
 }
 private NationalTollCatalog.Catalog loadBundled(){
  try(InputStream in=context.getAssets().open(SNAPSHOT);ByteArrayOutputStream out=new ByteArrayOutputStream()){
   byte[] buffer=new byte[8192];int n;
   while((n=in.read(buffer))!=-1){if(out.size()+n>MAX_BYTES)throw new IOException("snapshot extensa");out.write(buffer,0,n);}
   var snapshot=NationalTollCatalog.decode(new String(out.toByteArray(),StandardCharsets.UTF_8));
   return snapshot.rejected()==0?snapshot:empty();
  }catch(Exception ignored){return empty();}
 }
 public NationalTollCatalog.Catalog loadDownloaded(){
  var file=new File(context.getFilesDir(),SNAPSHOT).toPath();
  return NationalCatalogStorage.loadManifest(file).isPresent()?NationalCatalogStorage.load(file):empty();
 }

 public boolean shouldRefresh(){
  NationalTollCatalog.Catalog catalog=loadDownloaded();
  return catalog.tolls().isEmpty()||Duration.between(catalog.retrievedAt(),Instant.now()).compareTo(Duration.ofDays(30))>=0;
 }
 public RefreshReport refresh(){
  synchronized(REFRESH_LOCK){return refreshLocked();}
 }
 private RefreshReport refreshLocked(){
  Instant now=Instant.now();
  NationalTollCatalog.Catalog previous=load();
  List<NationalCatalogSync.Payload> payloads=new ArrayList<>();
  List<String> issues=new ArrayList<>();
  List<String> audit=new ArrayList<>();

  try{
   String raw=download(TERASERV_URL);
   var parsed=NationalTollCatalog.parseTeraserv(raw,now,TERASERV_URL);
   audit.add("Teraserv: "+parsed.rawRows()+" linhas, "+parsed.catalog().tolls().size()+" praças, "+parsed.catalog().withCarTariff()+" com tarifa");
   payloads.add(new NationalCatalogSync.Payload("teraserv",NationalTollCatalog.SourceKind.AUXILIARY,TERASERV_URL,raw,NationalCatalogSync.Format.TERASERV));
  }catch(Exception ex){issues.add("Teraserv: "+shortError(ex));}

  String pageBase=PEDAGIO_INFO_URL.substring(0,PEDAGIO_INFO_URL.indexOf("offset="));
  Set<Integer> pageHashes=new HashSet<>();
  boolean completePages=false;
  for(int page=0;page<20;page++){
   String pageUrl=pageBase+"offset="+(page*1000);
   try{
    String raw=download(pageUrl);
    if(!pageHashes.add(raw.hashCode())){completePages=true;break;}
    var parsed=NationalTollCatalog.parsePedagioInfo(raw,now,pageUrl);
    audit.add("pedagio.info p."+page+": "+parsed.rawRows()+" linhas, "+parsed.catalog().tolls().size()+" praças, "+parsed.catalog().withCarTariff()+" com tarifa");
    payloads.add(new NationalCatalogSync.Payload("pedagio.info-"+page,NationalTollCatalog.SourceKind.AUXILIARY,pageUrl,raw));
    if(parsed.rawRows()<1000){completePages=true;break;}
   }catch(Exception ex){issues.add("pedagio.info página "+page+": "+shortError(ex));break;}
  }
  if(!completePages)issues.add("pedagio.info: limite de páginas atingido; cobertura pode estar parcial");

  List<String> antt=List.of(
   NationalPlazaCatalog.JSON_URL,
   NationalPlazaCatalog.DATASTORE_API_URL,
   NationalPlazaCatalog.DATASTORE_URL,
   NationalPlazaCatalog.URL
  );
  for(String url:antt){
   try{
    String raw=download(url);
    payloads.add(new NationalCatalogSync.Payload("antt-"+payloads.size(),NationalTollCatalog.SourceKind.OFFICIAL_ANTT,url,raw));
    break;
   }catch(Exception ex){issues.add("ANTT: "+shortError(ex));}
  }
  try{
   String raw=download(OfficialFreeFlowCatalog.SOURCE_URL);
   var parsed=OfficialFreeFlowCatalog.parse(raw,now);
   audit.add("ANTT Free Flow: "+parsed.catalog().tolls().size()+" pórticos cadastrados");
   payloads.add(new NationalCatalogSync.Payload("antt-free-flow",NationalTollCatalog.SourceKind.OFFICIAL_ANTT,OfficialFreeFlowCatalog.SOURCE_URL,raw,NationalCatalogSync.Format.ANTT_FREE_FLOW));
  }catch(Exception ex){issues.add("ANTT Free Flow: "+shortError(ex));}

  if(payloads.isEmpty()){
   return report(false,previous,0,0,0,"Nenhuma fonte respondeu; base anterior preservada. "+String.join(" | ",issues),now);
  }

  var result=NationalCatalogSync.synchronize(payloads,previous,now);
  if(!result.accepted()){
   return report(false,previous,0,0,0,result.message()+" "+String.join(" | ",issues),now);
  }

  NationalTollCatalog.Catalog finalCatalog=result.catalog();
  List<NationalCatalogManifest.SourceReceipt> receipts=receipts(payloads,result.attempts());
  try{
   String officialRioSp=download(OfficialRioSpTariffOverlay.SOURCE_URL);
   var overlay=OfficialRioSpTariffOverlay.apply(finalCatalog,officialRioSp,now);
   finalCatalog=overlay.catalog();
   audit.add("ANTT RioSP: "+overlay.updated()+" tarifas físicas atualizadas");
   receipts.add(NationalCatalogManifest.receipt("antt-riosp-tarifas",NationalTollCatalog.SourceKind.OFFICIAL_ANTT,
    OfficialRioSpTariffOverlay.SOURCE_URL,officialRioSp,overlay.updated()>0,overlay.updated(),
    overlay.updated()>0?"tarifas físicas conciliadas":"tabela sem correspondência no catálogo"));
   if(overlay.updated()==0)issues.add("ANTT RioSP: tabela sem correspondência no catálogo local");
  }catch(Exception ex){issues.add("ANTT RioSP: "+shortError(ex));}

  finalCatalog=OfficialAnchietaImigrantesCatalog.apply(finalCatalog);
  receipts.add(new NationalCatalogManifest.SourceReceipt("ecovias-siga-facil-2026",NationalTollCatalog.SourceKind.OFFICIAL_OPERATOR,
   OfficialAnchietaImigrantesCatalog.SOURCE,"",true,4,"Locais e tarifas conferidos em 17/12/2026"));
  var finalDiff=NationalCatalogSync.diff(previous,finalCatalog);
  var quality=NationalCatalogQuality.inspect(finalCatalog,now.atZone(ZoneOffset.UTC).toLocalDate());
  var manifest=NationalCatalogManifest.create(finalCatalog,quality,receipts,now);
  try{
   NationalCatalogStorage.writeBundleAtomically(new File(context.getFilesDir(),SNAPSHOT).toPath(),finalCatalog,manifest);
  }catch(IOException|RuntimeException ex){
   return report(false,previous,0,0,0,"Não foi possível gravar a base: "+shortError(ex),now);
  }
  String message=result.message()+" Qualidade final: "+quality.summary();
  if(!audit.isEmpty())message+=" Auditoria: "+String.join(" | ",audit)+".";
  if(!issues.isEmpty())message+=" Fontes não utilizadas: "+String.join(" | ",issues);
  return report(true,finalCatalog,finalDiff.added(),finalDiff.changed(),finalDiff.removed(),quality,manifest.version(),message,now);
 }

 private static List<NationalCatalogManifest.SourceReceipt> receipts(List<NationalCatalogSync.Payload> payloads,List<NationalCatalogSync.Attempt> attempts){
  Map<String,NationalCatalogSync.Attempt> byId=new HashMap<>();
  for(var attempt:attempts)byId.put(attempt.id(),attempt);
  List<NationalCatalogManifest.SourceReceipt> out=new ArrayList<>();
  for(var payload:payloads){
   var attempt=byId.get(payload.id());
   boolean accepted=attempt!=null&&attempt.accepted();
   int rows=attempt==null?0:attempt.rows();
   String note=attempt==null?"sem resultado":attempt.error();
   out.add(NationalCatalogManifest.receipt(payload.id(),payload.kind(),payload.url(),payload.body(),accepted,rows,note));
  }
  return out;
 }
 private RefreshReport report(boolean accepted,NationalTollCatalog.Catalog catalog,int added,int changed,int removed,String message,Instant now){
  NationalTollCatalog.Catalog safe=catalog==null?empty():catalog;
  var quality=NationalCatalogQuality.inspect(safe,now.atZone(ZoneOffset.UTC).toLocalDate());
  return report(accepted,safe,added,changed,removed,quality,"",message,now);
 }
 private RefreshReport report(boolean accepted,NationalTollCatalog.Catalog catalog,int added,int changed,int removed,NationalCatalogQuality.Report quality,String version,String message,Instant now){
  boolean complete=catalog.nationalCoverage()&&quality.blockers()==0&&quality.duplicateCandidates()==0;
  return new RefreshReport(accepted,complete,catalog.tolls().size(),Math.toIntExact(catalog.withCarTariff()),catalog.coveredUfs().size(),
   added,changed,removed,quality.coordinates(),quality.physical(),quality.freeFlow(),quality.blockers(),version,message,now);
 }
 private NationalTollCatalog.Catalog empty(){return new NationalTollCatalog.Catalog(List.of(),Instant.EPOCH,0,Set.of());}

 private static String download(String address)throws IOException{
  URL url=new URL(address);
  URLConnection connection=url.openConnection();
  if(!(connection instanceof HttpsURLConnection https))throw new IOException("somente HTTPS");
  https.setInstanceFollowRedirects(true);https.setConnectTimeout(15000);https.setReadTimeout(30000);
  https.setRequestProperty("Accept","application/json, text/csv, text/html");https.setRequestProperty("User-Agent","PontoPedagio-Android/0.0.71");
  try{
   int status=https.getResponseCode();if(status!=200)throw new IOException("HTTP "+status);
   try(InputStream in=https.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
    byte[] buffer=new byte[8192];int n;
    while((n=in.read(buffer))!=-1){if(out.size()+n>MAX_BYTES)throw new IOException("resposta extensa");out.write(buffer,0,n);}
    if(out.size()==0)throw new IOException("resposta vazia");
    return decode(out.toByteArray(),https.getContentType());
   }
  }finally{https.disconnect();}
 }
 private static String decode(byte[] bytes,String contentType){
  String type=contentType==null?"":contentType.toLowerCase(Locale.ROOT);
  return new String(bytes,type.contains("iso-8859-1")?StandardCharsets.ISO_8859_1:StandardCharsets.UTF_8);
 }
 private static String shortError(Exception ex){
  String message=ex.getMessage();if(message==null||message.isBlank())return ex.getClass().getSimpleName();
  return message.length()>120?message.substring(0,120):message;
 }
}
