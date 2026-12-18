package br.com.pontopedagio.app;

import android.content.Context;
import android.util.AtomicFile;
import br.com.pontopedagio.core.*;
import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;

/** Short-lived cache of public documents. No trip or driver information. */
final class TollResearchPageCache {
 private final File dir;
 private static final Object LOCK=new Object();
 private static final int MAX=2_000_000;
 TollResearchPageCache(Context c){dir=new File(c.getCacheDir(),"public-toll-research-v1");}
 private File path(URI u){return new File(dir,TariffSourceMonitor.digest(u.toString().getBytes(StandardCharsets.UTF_8))+".page");}
 TollResearchTraining.Page read(URI u){
  synchronized(LOCK){
   try(var in=new DataInputStream(new AtomicFile(path(u)).openRead())){
    if(in.readInt()!=1||!in.readUTF().equals(u.toString()))return null;
    Instant at=Instant.ofEpochMilli(in.readLong()),now=Instant.now();
    if(at.isAfter(now)||!now.isBefore(at.plus(Duration.ofHours(1))))return null;
    boolean html=in.readBoolean();int size=in.readInt();
    if(size<1||size>MAX)return null;byte[] bytes=new byte[size];in.readFully(bytes);
    int n=in.readInt();if(n<1||n>MAX)return null;byte[] text=new byte[n];in.readFully(text);
    if(in.read()!=-1)return null;
    return new TollResearchTraining.Page(u,new String(text,StandardCharsets.UTF_8),html,bytes,at);
   }catch(Exception e){return null;}
  }
 }
 void write(TollResearchTraining.Page p){
  byte[] text=p.text().getBytes(StandardCharsets.UTF_8),bytes=p.bytes();
  if(text.length>MAX||bytes.length>MAX)return;
  synchronized(LOCK){
   if(!dir.exists()&&!dir.mkdirs())return;
   var f=new AtomicFile(path(p.url()));FileOutputStream stream=null;
   try{
    stream=f.startWrite();var out=new DataOutputStream(stream);
    out.writeInt(1);out.writeUTF(p.url().toString());out.writeLong(p.observed().toEpochMilli());out.writeBoolean(p.html());
    out.writeInt(bytes.length);out.write(bytes);out.writeInt(text.length);out.write(text);out.flush();f.finishWrite(stream);
   }catch(Exception e){if(stream!=null)f.failWrite(stream);}
   File[] files=dir.listFiles((d,n)->n.endsWith(".page"));
   if(files!=null&&files.length>32){
    Arrays.sort(files,Comparator.comparingLong(File::lastModified));
    for(int i=0;i<files.length-32;i++)new AtomicFile(files[i]).delete();
   }
  }
 }
}
