package br.com.pontopedagio.app;

import android.content.Context;
import android.util.AtomicFile;
import br.com.pontopedagio.core.TariffRevisionLedger;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class TariffWatchStore {
 private static final Object LOCK=new Object();
 private final AtomicFile file;
 TariffWatchStore(Context context){file=new AtomicFile(new File(context.getFilesDir(),"tariff-revisions-v1.txt"));}
 List<TariffRevisionLedger.Revision> load(){
  synchronized(LOCK){
   if(!file.getBaseFile().exists()&&!new File(file.getBaseFile().getPath()+".bak").exists())return List.of();
   try(var in=file.openRead();var out=new ByteArrayOutputStream()){
    byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>2_000_000)throw new IOException("Registro extenso");out.write(b,0,n);}
    return TariffRevisionLedger.decode(out.toString(StandardCharsets.UTF_8.name()));
   }catch(IOException|RuntimeException ex){throw new IllegalStateException("Registro de revisões indisponível",ex);}
  }
 }
 void add(Collection<TariffRevisionLedger.Revision> incoming)throws IOException{
  synchronized(LOCK){
   var merged=TariffRevisionLedger.merge(load(),incoming);
   byte[] bytes=TariffRevisionLedger.encode(merged).getBytes(StandardCharsets.UTF_8);
   FileOutputStream out=null;
   try{out=file.startWrite();out.write(bytes);file.finishWrite(out);}
   catch(IOException|RuntimeException e){if(out!=null)file.failWrite(out);throw e;}
  }
 }
 static android.content.SharedPreferences prefs(Context context){return context.getSharedPreferences("tariff-watch-v1",Context.MODE_PRIVATE);}
 static boolean hasPending(Context context){
  return prefs(context).getAll().entrySet().stream().anyMatch(e->e.getKey().startsWith("pending:")&&Boolean.TRUE.equals(e.getValue()));
 }
 static String summary(Context context){
  var p=prefs(context);int pending=0,failed=0;var details=new StringBuilder();
  for(var entry:new TreeMap<>(p.getAll()).entrySet())if(Boolean.TRUE.equals(entry.getValue())){
   String k=entry.getKey(),id="";
   if(k.startsWith("pending:")){pending++;id=k.substring(k.lastIndexOf(':')+1);}
   if(k.startsWith("failed:")){failed++;id=k.substring(7);}
   if(!id.isEmpty()&&details.length()<900)details.append("\n").append(p.getString("url:"+id,"Fonte pendente"));
  }
  return "Acompanhamento de tarifas: "+p.getString("lastCycle","ainda não concluído")+
   "\nFontes cadastradas no último ciclo: "+p.getInt("sources",0)+
   " | Concessões federais localizadas: "+p.getInt("roots",0)+
   "\nNomes sem correspondência única: "+(p.getInt("unresolved",-1)<0?"consulta indisponível":p.getInt("unresolved",0))+
   "\nEscopos com aplicação automática: "+p.getInt("automaticScopes",0)+
   " | Alterações ou atos pendentes: "+pending+" | Falhas de consulta: "+failed+
   "\nRevisões registradas: "+new TariffWatchStore(context).load().size()+details;
 }
}
