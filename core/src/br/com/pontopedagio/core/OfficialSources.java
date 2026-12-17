package br.com.pontopedagio.core;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
/** Public source acquisition only. Retrieved bytes are not automatically validated tariffs. */
public final class OfficialSources {
 private OfficialSources(){}
 public enum Source {
  ANTT_RIOSP("https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/ccr-rio-sp/tarifas-de-pedagio"),
  ANTT_FREE_FLOW(OfficialFreeFlowCatalog.SOURCE_URL),
  ANTT_RIOMINAS("https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/ecoriominas/revisoes-e-reajustes/tarifas-de-pedagios"),
  MOTIVA_RIOSP("https://rodovias.motiva.com.br/riosp/servicos/calcular-pedagio/"),
  ECOVIAS_RIOMINAS("https://www.ecoviasriominas.com.br/noticias/releases/reajuste-de-tarifas-de-pedagio-da-ecovias-rio-minas-passa-a-valer-neste-domingo-22-03-254239");
  public final String url;Source(String u){url=u;}
 }
 public record Retrieved(Source source,Instant fetchedAt,String html){}
 public static Retrieved fetch(Source source)throws IOException{
  Objects.requireNonNull(source);
  var c=(javax.net.ssl.HttpsURLConnection)new URL(source.url).openConnection();
  c.setConnectTimeout(10000);c.setReadTimeout(10000);c.setInstanceFollowRedirects(false);c.setRequestMethod("GET");
  c.setRequestProperty("Accept","text/html");c.setRequestProperty("User-Agent","PontoPedagio/0.0.17");
  try{
   if(c.getResponseCode()!=200)throw new IOException("Fonte indisponível: HTTP "+c.getResponseCode());
   try(var in=c.getInputStream();var out=new ByteArrayOutputStream()){
    byte[] buffer=new byte[8192];int n;while((n=in.read(buffer))!=-1){if(out.size()+n>2_000_000)throw new IOException("Resposta extensa");out.write(buffer,0,n);}
    if(out.size()==0)throw new IOException("Fonte vazia");return new Retrieved(source,Instant.now(),new String(out.toByteArray(),StandardCharsets.UTF_8));
   }
  }finally{c.disconnect();}
 }
}
