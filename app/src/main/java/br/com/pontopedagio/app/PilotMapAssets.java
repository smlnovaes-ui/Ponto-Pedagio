package br.com.pontopedagio.app;

import android.content.Context;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Comparator;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.json.JSONObject;

/** Maps travel inside the signed pilot APK; no filesystem path or archive is accepted from an Intent. */
final class PilotMapAssets {
 private PilotMapAssets(){}
 static synchronized File config(Context context)throws Exception{
  File integration=new File(context.getFilesDir(),"valhalla-test.json");
  // The existing emulator harness provisions this private file; phone builds use packaged assets.
  if(integration.isFile())return integration;
  File config=new File(context.getFilesDir(),"ponto-pilot-"+BuildConfig.VERSION_CODE+".json");
  if(config.isFile())return config;
  Path stage=Files.createTempDirectory(context.getFilesDir().toPath(),"ponto-tiles-");
  boolean ready=false;
  try{
   long total=0;int count=0;
   try(var in=new ZipInputStream(context.getAssets().open("ponto-mapas.zip"))){
    byte[] buffer=new byte[64*1024];
    for(ZipEntry e;(e=in.getNextEntry())!=null;){
     String name=e.getName();
     if(e.isDirectory()||!name.matches("[012](?:/\\d{3})+\\.gph")||++count>100000)
      throw new IOException("Entrada não permitida no mapa");
     Path dest=stage.resolve(name);Files.createDirectories(dest.getParent());
     long bytes=0;
     try(var out=Files.newOutputStream(dest,StandardOpenOption.CREATE_NEW)){
      for(int n;(n=in.read(buffer))!=-1;){
       bytes+=n;total+=n;
       if(bytes>64_000_000L||total>2_000_000_000L)throw new IOException("Mapa excede o limite");
       out.write(buffer,0,n);
      }
     }
     if(bytes==0)throw new IOException("Bloco de mapa vazio");
     in.closeEntry();
    }
   }
   if(count==0)throw new IOException("Mapas indisponíveis");
   byte[] template;
   try(var in=context.getAssets().open("ponto-mapas.json")){
    ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[4096];
    for(int n;(n=in.read(buf))!=-1;){if(out.size()+n>256000)throw new IOException("Configuração excessiva");out.write(buf,0,n);}
    template=out.toByteArray();
   }
   JSONObject json=new JSONObject(new String(template,StandardCharsets.UTF_8));
   json.getJSONObject("mjolnir").put("tile_dir",stage.toAbsolutePath().toString()).put("tile_extract","");
   var temp=Files.createTempFile(context.getFilesDir().toPath(),"ponto-config-",".tmp");
   try{
    Files.write(temp,json.toString().getBytes(StandardCharsets.UTF_8));
    Files.move(temp,config.toPath(),StandardCopyOption.ATOMIC_MOVE);
   }finally{Files.deleteIfExists(temp);}
   ready=true;return config;
  }finally{
   if(!ready)try(var paths=Files.walk(stage)){
    for(var path:paths.sorted(Comparator.reverseOrder()).collect(java.util.stream.Collectors.toList()))Files.deleteIfExists(path);
   }
  }
 }
}
