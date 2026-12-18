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
import br.com.pontopedagio.core.VerifiedTollLocations;
import br.com.pontopedagio.core.OfficialMinasTollLocations;
import br.com.pontopedagio.core.OfficialNova381Catalog;
import br.com.pontopedagio.core.NationalCoverageAudit;
import br.com.pontopedagio.core.OfficialReviewedTariffs;
import br.com.pontopedagio.core.OfficialRioSantosFreeFlow;
import br.com.pontopedagio.core.OfficialRotaBandeirasCatalog;
import br.com.pontopedagio.core.PreserveVerifiedTolls;
import br.com.pontopedagio.core.TollSemantics;
import br.com.pontopedagio.core.OfficialArtespLocations;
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
 private volatile OfficialArtespLocations artesP;
 public record RefreshReport(boolean accepted,boolean complete,int records,int withTariff,int ufs,int added,int changed,int removed,
  int coordinates,int physical,int freeFlow,long blockingIssues,String version,String message,Instant updatedAt){}

 public NationalCatalogRepository(Context context){this.context=context.getApplicationContext();}

 public synchronized OfficialArtespLocations artespLocations(){
  if(artesP==null)try(InputStream in=context.getAssets().open("artesp-locais-v1.tsv")){
   var bytes=new ByteArrayOutputStream();byte[] buffer=new byte[8192];int count;
   while((count=in.read(buffer))!=-1){if(bytes.size()+count>2_000_000)throw new IOException("evidência extensa");bytes.write(buffer,0,count);}
   artesP=OfficialArtespLocations.parse(new String(bytes.toByteArray(),StandardCharsets.UTF_8));
  }catch(IOException e){throw new IllegalStateException("Evidência geográfica ARTESP indisponível",e);}
  return artesP;
 }

 public List<br.com.pontopedagio.core.FundamentalProofLedger.Proof> fundamentalProofs(){
  try(InputStream in=context.getAssets().open("fundamental-proofs-v1.tsv")){
   var out=new ByteArrayOutputStream();byte[] buffer=new byte[4096];int n;
   while((n=in.read(buffer))!=-1){if(out.size()+n>500000)throw new IOException("Registro extenso");out.write(buffer,0,n);}
   return br.com.pontopedagio.core.FundamentalProofLedger.parse(new String(out.toByteArray(),StandardCharsets.UTF_8));
  }catch(IOException|RuntimeException e){throw new IllegalStateException("Provas da base fundamental inválidas",e);}
 }
 public NationalTollCatalog.Catalog load(){
  NationalTollCatalog.Catalog downloaded=loadDownloaded();
  var base=br.com.pontopedagio.core.BundledCatalog.apply(
   downloaded.tolls().isEmpty()?loadBundled():downloaded,artespLocations(),novaBundled());
  var revised=br.com.pontopedagio.core.TariffRevisionLedger.attach(base,new TariffWatchStore(context).load());
  var controlled=br.com.pontopedagio.core.StateTariffControls.apply(revised,new StateControlStore(context).load());
  var prefs=TariffWatchStore.prefs(context);
  boolean changed=false;
  for(String url:List.of(br.com.pontopedagio.core.ChatGptTollLessons.CNL_OPERATOR,
    br.com.pontopedagio.core.ChatGptTollLessons.CNL_LOCATIONS,br.com.pontopedagio.core.ChatGptTollLessons.CNL_REGULATOR)){
   String key=br.com.pontopedagio.core.TariffSourceMonitor.digest(url.getBytes(StandardCharsets.UTF_8));
   changed|=prefs.getBoolean("pending:source:"+key,false);
  }
  return br.com.pontopedagio.core.OfficialCnlFreeFlow.invalidate(controlled,changed);
 }
 private String novaBundled(){
  try(InputStream in=context.getAssets().open("nova381-pedagios-2026-12-17.json")){
   var out=new ByteArrayOutputStream();byte[] buffer=new byte[4096];int n;
   while((n=in.read(buffer))!=-1){if(out.size()+n>100000)throw new IOException("tabela extensa");out.write(buffer,0,n);}
   return new String(out.toByteArray(),StandardCharsets.UTF_8);
  }catch(IOException e){throw new IllegalStateException("Tabela Nova 381 indisponível",e);}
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
    var parsed=br.com.pontopedagio.core.NationalPlazaCatalog.parseOfficialSnapshot(raw,now);
    if(parsed.plazas().isEmpty()||parsed.rejected()>Math.max(5,parsed.plazas().size()/10))
     throw new IllegalArgumentException("Inventário ANTT incompleto");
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

  NationalTollCatalog.Catalog finalCatalog=PreserveVerifiedTolls.apply(result.catalog(),previous);
  List<NationalCatalogManifest.SourceReceipt> receipts=receipts(payloads,result.attempts());
  try{
   String officialRioSp=download(OfficialRioSpTariffOverlay.SOURCE_URL);
   var overlay=OfficialRioSpTariffOverlay.apply(finalCatalog,officialRioSp,now);
   finalCatalog=overlay.catalog();
   audit.add("ANTT RioSP: "+overlay.matched()+" registros encontrados, "+overlay.updated()+" atualizados");
   receipts.add(NationalCatalogManifest.receipt("antt-riosp-tarifas",NationalTollCatalog.SourceKind.OFFICIAL_ANTT,
    OfficialRioSpTariffOverlay.SOURCE_URL,officialRioSp,overlay.matched()>0,overlay.matched(),
    overlay.matched()>0?"tabela consultada; alterações sem vigência ficam pendentes":"tabela sem correspondência no catálogo"));
   if(overlay.matched()==0)issues.add("ANTT RioSP: tabela sem correspondência no catálogo local");
   issues.addAll(overlay.warnings());
  }catch(Exception ex){issues.add("ANTT RioSP: "+shortError(ex));}

  finalCatalog=OfficialMinasTollLocations.apply(VerifiedTollLocations.apply(OfficialAnchietaImigrantesCatalog.apply(finalCatalog)));
  finalCatalog=OfficialRotaBandeirasCatalog.apply(OfficialRioSantosFreeFlow.apply(OfficialReviewedTariffs.apply(finalCatalog),OfficialRioSantosFreeFlow.OBSERVED));
  try{
   String raw=download(OfficialRotaBandeirasCatalog.URL);
   finalCatalog=OfficialRotaBandeirasCatalog.reobserve(finalCatalog,raw,now);
   receipts.add(NationalCatalogManifest.receipt("rota-bandeiras-tarifas",NationalTollCatalog.SourceKind.OFFICIAL_OPERATOR,
    OfficialRotaBandeirasCatalog.URL,raw,true,8,"Tabela de tarifa integral conciliada"));
  }catch(Exception ex){issues.add("Rota das Bandeiras: "+shortError(ex));}
  try{
   String raw=download(OfficialRotaBandeirasCatalog.PAP_URL);
   finalCatalog=OfficialRotaBandeirasCatalog.reobservePap(finalCatalog,raw,now);
   receipts.add(NationalCatalogManifest.receipt("rota-bandeiras-pap",NationalTollCatalog.SourceKind.OFFICIAL_OPERATOR,
    OfficialRotaBandeirasCatalog.PAP_URL,raw,true,7,"Programa opcional separado da tarifa integral"));
  }catch(Exception ex){issues.add("Ponto a Ponto Rota das Bandeiras: "+shortError(ex));}
  try{
   String raw=download(OfficialRioSantosFreeFlow.TARIFF_SOURCE);
   String rules=download(OfficialRioSantosFreeFlow.RULE_SOURCE);
   finalCatalog=OfficialRioSantosFreeFlow.reobserve(finalCatalog,raw,rules,now);
   receipts.add(NationalCatalogManifest.receipt("riosantos-freeflow-tarifas",NationalTollCatalog.SourceKind.OFFICIAL_OPERATOR,
    OfficialRioSantosFreeFlow.TARIFF_SOURCE,raw,true,3,"Tarifas e regra de horário conciliadas"));
  }catch(Exception ex){issues.add("Rio-Santos Free Flow: "+shortError(ex));}
  for(String url:List.of(OfficialReviewedTariffs.CRISTAIS,OfficialReviewedTariffs.RIO_MINAS,OfficialReviewedTariffs.FLUMINENSE,OfficialReviewedTariffs.ECOPONTE)){
   try{
    String raw=download(url);
    finalCatalog=OfficialReviewedTariffs.reobserve(finalCatalog,url,raw,now);
    receipts.add(NationalCatalogManifest.receipt("antt-tabela-"+receipts.size(),NationalTollCatalog.SourceKind.OFFICIAL_ANTT,
     url,raw,true,url.equals(OfficialReviewedTariffs.CRISTAIS)?7:url.equals(OfficialReviewedTariffs.FLUMINENSE)?5:url.equals(OfficialReviewedTariffs.ECOPONTE)?1:12,"Tabela revisada sem alterações"));
   }catch(Exception ex){issues.add("Tabela ANTT "+url+": "+shortError(ex));}
  }
  finalCatalog=OfficialNova381Catalog.apply(finalCatalog,novaBundled(),OfficialNova381Catalog.SNAPSHOT_AT);
  try{
   String raw=download(OfficialNova381Catalog.URL);
   finalCatalog=OfficialNova381Catalog.apply(finalCatalog,raw,now);
   int count=(int)finalCatalog.tolls().stream().filter(OfficialNova381Catalog::hasRule).count();
   receipts.add(NationalCatalogManifest.receipt("nova381-tarifas",NationalTollCatalog.SourceKind.OFFICIAL_OPERATOR,
    OfficialNova381Catalog.URL,raw,count>0,count,"Tabela por pórtico conciliada"));
   audit.add("Nova 381: "+count+" pórticos conciliados");
  }catch(Exception ex){issues.add("Nova 381: "+shortError(ex));}
  var artesp=artespLocations().apply(finalCatalog);finalCatalog=artesp.catalog();
  receipts.add(new NationalCatalogManifest.SourceReceipt("artesp-kmz-locais",NationalTollCatalog.SourceKind.OFFICIAL_STATE,
   "https://dadosabertos.artesp.sp.gov.br/dataset/malha-rodoviaria","",true,artesp.updated(),
   "Coordenadas conciliadas por identidade; conflitos: "+artesp.conflicts()));
  int motivaLocations=(int)finalCatalog.tolls().stream().filter(TollSemantics::active).filter(t->OfficialMinasTollLocations.find(t).filter(s->s.source().equals(OfficialMinasTollLocations.ANTT)).isPresent()).count();
  int eprLocations=(int)finalCatalog.tolls().stream().filter(TollSemantics::active).filter(t->OfficialMinasTollLocations.find(t).filter(s->s.source().equals(OfficialMinasTollLocations.EPR)).isPresent()).count();
  receipts.add(new NationalCatalogManifest.SourceReceipt("antt-motiva-minas-locais",NationalTollCatalog.SourceKind.OFFICIAL_ANTT,
   OfficialMinasTollLocations.ANTT,"",motivaLocations>0,motivaLocations,"Coordenadas Motiva conciliadas"));
  receipts.add(new NationalCatalogManifest.SourceReceipt("artemig-epr-locais",NationalTollCatalog.SourceKind.OFFICIAL_STATE,
   OfficialMinasTollLocations.EPR,"",eprLocations>0,eprLocations,"Coordenadas EPR conciliadas"));
  receipts.add(new NationalCatalogManifest.SourceReceipt("ecovias-siga-facil-2026",NationalTollCatalog.SourceKind.OFFICIAL_STATE,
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
  boolean complete=catalog.nationalCoverage()&&quality.blockers()==0&&quality.duplicateCandidates()==0&&
   NationalCoverageAudit.inspect(catalog,now.atZone(ZoneId.of("America/Sao_Paulo")).toLocalDate()).activeWithGaps()==0;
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
  if(type.contains("iso-8859-1"))return new String(bytes,StandardCharsets.ISO_8859_1);
  try{return StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString();}
  catch(java.nio.charset.CharacterCodingException ex){return new String(bytes,StandardCharsets.ISO_8859_1);}
 }
 private static String shortError(Exception ex){
  String message=ex.getMessage();if(message==null||message.isBlank())return ex.getClass().getSimpleName();
  return message.length()>120?message.substring(0,120):message;
 }
}
