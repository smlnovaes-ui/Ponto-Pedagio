package br.com.pontopedagio.app;

import android.content.Context;
import br.com.pontopedagio.core.NationalCatalogSync;
import br.com.pontopedagio.core.NationalPlazaCatalog;
import br.com.pontopedagio.core.NationalTollCatalog;
import br.com.pontopedagio.core.OfficialRioSpTariffOverlay;
import java.io.*;
import java.net.*;
import javax.net.ssl.HttpsURLConnection;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.util.*;

/**
 * Armazenamento atômico do catálogo nacional no aparelho.
 * A atualização pode ser manual ou disparada pelo trabalho mensal.
 */
public final class NationalCatalogRepository {
 public static final String PEDAGIO_INFO_URL="https://pedagio.info/api/tarifas?limit=1000&offset=0";
 public static final String TERASERV_URL="https://www.teraserv.com.br/ferramentas/pedagios/pracas.json";
 public static final String SNAPSHOT_FILE="national-toll-catalog-v1.snapshot";
 private static final String SNAPSHOT=SNAPSHOT_FILE;
 private static final int MAX_BYTES=16_000_000;
 private static final Object REFRESH_LOCK=new Object();
 private final Context context;
 public record RefreshReport(boolean accepted,boolean complete,int records,int withTariff,int ufs,int added,int changed,int removed,String message,Instant updatedAt){}

 public NationalCatalogRepository(Context context){this.context=context.getApplicationContext();}

 public NationalTollCatalog.Catalog load(){
  File file=new File(context.getFilesDir(),SNAPSHOT);
  if(!file.isFile())return empty();
  try{
   if(file.length()>MAX_BYTES)throw new IOException("snapshot extensa");
   String data=new String(Files.readAllBytes(file.toPath()),StandardCharsets.UTF_8);
   return NationalTollCatalog.decode(data);
  }catch(Exception ignored){return empty();}
 }

 public boolean shouldRefresh(){
  NationalTollCatalog.Catalog catalog=load();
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

  if(payloads.isEmpty()){
   return report(false,previous,0,0,0,0,0,"Nenhuma fonte respondeu; base anterior preservada. "+String.join(" | ",issues),now);
  }

  var result=NationalCatalogSync.synchronize(payloads,previous,now);
  if(!result.accepted()){
   return report(false,previous,0,0,0,0,0,result.message()+" "+String.join(" | ",issues),now);
  }

  NationalTollCatalog.Catalog finalCatalog=result.catalog();
  try{
   String officialRioSp=download(OfficialRioSpTariffOverlay.SOURCE_URL);
   var overlay=OfficialRioSpTariffOverlay.apply(finalCatalog,officialRioSp,now);
   finalCatalog=overlay.catalog();
   audit.add("ANTT RioSP: "+overlay.updated()+" tarifas físicas atualizadas");
   if(overlay.updated()==0)issues.add("ANTT RioSP: tabela sem correspondência no catálogo local");
  }catch(Exception ex){issues.add("ANTT RioSP: "+shortError(ex));}

  var finalDiff=NationalCatalogSync.diff(previous,finalCatalog);
  try{
   writeAtomically(finalCatalog);
  }catch(IOException ex){
   return report(false,previous,0,0,0,0,0,"Não foi possível gravar a base: "+shortError(ex),now);
  }
  String message=result.message();
  if(!audit.isEmpty())message+=" Auditoria: "+String.join(" | ",audit)+".";
  if(!issues.isEmpty())message+=" Fontes não utilizadas: "+String.join(" | ",issues);
  return report(true,finalCatalog,finalDiff.added(),finalDiff.changed(),finalDiff.removed(),finalCatalog.tolls().size(),Math.toIntExact(finalCatalog.withCarTariff()),message,now);
 }

 private RefreshReport report(boolean accepted,NationalTollCatalog.Catalog c,int added,int changed,int removed,int records,int withTariff,String message,Instant now){
  return new RefreshReport(accepted,c!=null&&c.nationalCoverage(),records,withTariff,c==null?0:c.coveredUfs().size(),added,changed,removed,message,now);
 }
 private NationalTollCatalog.Catalog empty(){return new NationalTollCatalog.Catalog(List.of(),Instant.EPOCH,0,Set.of());}

 private void writeAtomically(NationalTollCatalog.Catalog catalog)throws IOException{
  Path dir=context.getFilesDir().toPath();Files.createDirectories(dir);
  Path target=dir.resolve(SNAPSHOT),tmp=Files.createTempFile(dir,"national-toll-",".tmp");
  try{
   Files.write(tmp,NationalTollCatalog.encode(catalog).getBytes(StandardCharsets.UTF_8),StandardOpenOption.TRUNCATE_EXISTING);
   try{Files.move(tmp,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
   catch(AtomicMoveNotSupportedException ex){Files.move(tmp,target,StandardCopyOption.REPLACE_EXISTING);}
  }finally{Files.deleteIfExists(tmp);}
 }

 private static String download(String address)throws IOException{
  URL url=new URL(address);
  URLConnection connection=url.openConnection();
  if(!(connection instanceof HttpsURLConnection https))throw new IOException("somente HTTPS");
  https.setInstanceFollowRedirects(true);https.setConnectTimeout(15000);https.setReadTimeout(30000);
  https.setRequestProperty("Accept","application/json, text/csv");https.setRequestProperty("User-Agent","PontoPedagio-Android/0.0.70");
  try{
   int status=https.getResponseCode();if(status!=200)throw new IOException("HTTP "+status);
   try(InputStream in=https.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
    byte[] buffer=new byte[8192];int n;
    while((n=in.read(buffer))!=-1){if(out.size()+n>MAX_BYTES)throw new IOException("resposta extensa");out.write(buffer,0,n);}
    if(out.size()==0)throw new IOException("resposta vazia");
    return out.toString(StandardCharsets.UTF_8);
   }
  }finally{https.disconnect();}
 }
 private static String shortError(Exception ex){
  String message=ex.getMessage();if(message==null||message.isBlank())return ex.getClass().getSimpleName();
  return message.length()>120?message.substring(0,120):message;
 }
}
