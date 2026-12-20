package br.com.pontopedagio.app;

import android.content.Context;
import br.com.pontopedagio.core.JurisdictionDiscovery;
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader;
import com.tom_roush.pdfbox.pdmodel.PDDocument;
import com.tom_roush.pdfbox.text.PDFTextStripper;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Optional online discovery. Only public road, UF, km and date are sent to the configured search. */
final class JurisdictionResearch {
 private static final String PREF="jurisdiction-research";
 static String endpoint(Context c){return c.getSharedPreferences(PREF,Context.MODE_PRIVATE).getString("endpoint","");}
 static void configure(Context c,String raw){
  String value=raw.strip();
  if(!value.isEmpty())new JurisdictionDiscovery.Searx(URI.create(value));
  c.getSharedPreferences(PREF,Context.MODE_PRIVATE).edit().putString("endpoint",value).apply();
 }
 static JurisdictionDiscovery.Result run(Context c,JurisdictionDiscovery.Segment segment,int queries,int pages){
  String base=endpoint(c);
  if(base.isBlank())return new JurisdictionDiscovery.Result(JurisdictionDiscovery.Status.UNRESOLVED,List.of(),List.of(),List.of(),
    List.of("Pesquisa de jurisdição não configurada."));
  PDFBoxResourceLoader.init(c.getApplicationContext());
  return JurisdictionDiscovery.discover(segment,new JurisdictionDiscovery.Searx(URI.create(base)),
    JurisdictionResearch::read,queries,pages);
 }
 private static String read(URI original)throws IOException{
  URI u=original;
  boolean government=JurisdictionDiscovery.official(original);
  for(int redirects=0;redirects<=4;redirects++){
   if(government?!JurisdictionDiscovery.official(u):
      !JurisdictionDiscovery.publicHttps(u)||!original.getHost().equalsIgnoreCase(u.getHost()))
    throw new IOException("Redirecionamento fora da origem autorizada");
   if(!government)for(InetAddress address:InetAddress.getAllByName(u.getHost())){
    byte[] a=address.getAddress();int first=a[0]&255,second=a[1]&255;
    if(address.isAnyLocalAddress()||address.isLoopbackAddress()||address.isSiteLocalAddress()||
       address.isLinkLocalAddress()||address.isMulticastAddress()||
       (a.length==16&&(first&0xfe)==0xfc)||
       (a.length==4&&(first==0||first==127||first>=224||(first==100&&second>=64&&second<=127))))
     throw new IOException("Endereço de rede não público");
   }
   HttpURLConnection c=(HttpURLConnection)u.toURL().openConnection();
   c.setInstanceFollowRedirects(false);c.setConnectTimeout(8000);c.setReadTimeout(12000);
   c.setRequestProperty("User-Agent","PontoRota-PublicResearch/1.0");
   try{
    int status=c.getResponseCode();
    if(status>=300&&status<400){
     String location=c.getHeaderField("Location");
     if(location==null)throw new IOException("Redirecionamento inválido");
     u=u.resolve(location);continue;
    }
    if(status!=200)throw new IOException("HTTP "+status);
    byte[] bytes;
    try(var in=c.getInputStream();var out=new ByteArrayOutputStream()){
     byte[] buf=new byte[8192];int n;long start=System.nanoTime();
     while((n=in.read(buf))!=-1){
      if(out.size()+n>4_000_000||System.nanoTime()-start>20_000_000_000L)throw new IOException("Documento extenso");
      out.write(buf,0,n);
     }
     bytes=out.toByteArray();
    }
    if(bytes.length>=5&&new String(bytes,0,5,StandardCharsets.US_ASCII).equals("%PDF-")){
     try(var doc=PDDocument.load(bytes)){
      if(doc.getNumberOfPages()>50)throw new IOException("PDF extenso");
      var stripper=new PDFTextStripper();stripper.setSortByPosition(true);
      return stripper.getText(doc);
     }
    }
    return new String(bytes,StandardCharsets.UTF_8);
   }finally{c.disconnect();}
  }
  throw new IOException("Limite de redirecionamentos");
 }
 /** Check a bounded set of nearby catalog candidates in both directions. */
 static String route(Context c,br.com.pontopedagio.core.OpenRouting.Geometry ida,
                     br.com.pontopedagio.core.OpenRouting.Geometry volta,
                     br.com.pontopedagio.core.NationalTollCatalog.Catalog catalog,java.time.LocalDate day){
  if(endpoint(c).isBlank())return "";
  var plazas=br.com.pontopedagio.core.NationalTollCatalog.toPlazaCatalog(catalog);
  var segments=new LinkedHashSet<JurisdictionDiscovery.Segment>();
  for(var geometry:List.of(ida,volta)){
   for(var candidate:br.com.pontopedagio.core.RouteCorridor.discover(geometry,plazas,day,80)){
    var p=candidate.plaza();
    try{segments.add(new JurisdictionDiscovery.Segment(p.road(),p.uf(),p.kmMeters(),day));}
    catch(IllegalArgumentException ignored){}
   }
  }
  var out=new StringBuilder("\n\nPesquisa online de jurisdição · candidatos próximos da rota\n");
  if(segments.isEmpty())return out.append("Nenhum km candidato no catálogo local. Use a pesquisa manual para um trecho conhecido.").toString();
  int count=0;
  for(var segment:segments){
   if(count++>=3)break;
   out.append("\n").append(segment.road()).append("/").append(segment.uf()).append(" km ").append(segment.km()).append("\n");
   out.append(describe(run(c,segment,3,4))).append("\n");
  }
  if(segments.size()>3){
   out.append("\nTrechos pendentes para pesquisa manual\n");int i=0;
   for(var segment:segments)if(i++>=3&&i<=23)
    out.append(segment.road()).append("/").append(segment.uf()).append(" km ").append(segment.km()).append("\n");
   if(segments.size()>23)out.append("Outros trechos pendentes · ").append(segments.size()-23).append("\n");
  }
  return out.toString();
 }
 static String describe(JurisdictionDiscovery.Result result){
  String status=switch(result.status()){
   case CANDIDATES -> "Indícios encontrados";
   case CONFLICT -> "Fontes conflitantes";
   case UNRESOLVED -> "Sem confirmação";
  };
  var out=new StringBuilder("Pesquisa de jurisdição · ").append(status).append("\n");
  for(var e:result.evidence()){
   out.append("\nFiscalização sugerida · ").append(e.regulator().isEmpty()?"A confirmar":e.regulator())
    .append("\nOperadora sugerida · ").append(e.operator().isEmpty()?"A confirmar":e.operator())
    .append("\nPeríodo · ").append(switch(e.period()){
     case WITHIN_EXPLICIT_RANGE -> "Dentro da faixa informada";
     case OUTSIDE_EXPLICIT_RANGE -> "Fora da faixa informada";
     case UNKNOWN -> "A confirmar";
    }).append("\n").append(e.source()).append("\n").append(e.excerpt()).append("\n");
  }
  for(var p:result.prices())out.append("\nTarifa integral candidata · R$ ").append(p.amount().toPlainString())
   .append("\n").append(p.source()).append("\n")
   .append(p.linkedFrom()==null?"":"Vinculado por "+p.linkedFrom()+"\n").append(p.excerpt()).append("\n");
  for(var d:result.documents())out.append("\nDocumento candidato · ").append(d.title()).append("\n").append(d.url()).append("\n");
  out.append("\nA vigência e o vínculo com o contrato exigem conferência. Nenhuma tarifa foi aprovada por esta pesquisa.");
  out.append("\nTentativas de pesquisa");
  for(String a:result.attempts())out.append("\n").append(a);
  return out.toString();
 }
}
