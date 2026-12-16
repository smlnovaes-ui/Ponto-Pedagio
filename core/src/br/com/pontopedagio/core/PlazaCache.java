package br.com.pontopedagio.core;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
/** Atomic snapshot, monthly refresh on use, explicit stale fallback. No tariff validation. */
public final class PlazaCache {
 private PlazaCache(){}
 public interface Download {String get()throws IOException;}
 public record Snapshot(NationalPlazaCatalog.Catalog catalog,boolean stale,String note){}
 private static NationalPlazaCatalog.Catalog read(Path path)throws IOException{
  if(Files.size(path)>8_100_000)throw new IOException("Cache extenso");
  String data=new String(Files.readAllBytes(path),StandardCharsets.UTF_8);int idx=data.indexOf('\n');
  if(idx<0)throw new IOException("Cache inválido");
  return validate(data.substring(idx+1),Instant.parse(data.substring(0,idx)));
 }
 private static NationalPlazaCatalog.Catalog validate(String csv,Instant now){
  var c=NationalPlazaCatalog.parse(csv,now);
  if(c.plazas().isEmpty()||c.rejected()>c.plazas().size()/10)throw new IllegalArgumentException("Base incompleta");
  // The ANTT export is not exhaustive for state/regional concessions. Keep
  // the federal snapshot, then add reviewed regional locations before route
  // matching so a route is not silently treated as toll-free.
  return RegionalPlazaCatalog.merge(c);
 }
 /** Explicit import of an official CSV; local receipt time does not establish source publication time. */
 public static synchronized Snapshot importOfficial(Path path,String raw,Instant received)throws IOException{
  var fresh=validate(raw,received);NationalPlazaCatalog.Catalog old=null;
  try{old=read(path);}catch(IOException|RuntimeException ignored){}
  if(old!=null&&fresh.plazas().size()<old.plazas().size()*0.8)throw new IOException("Redução abrupta; investigar");
  Path parent=path.toAbsolutePath().getParent();Files.createDirectories(parent);
  Path tmp=Files.createTempFile(parent,"plazas-",".tmp");
  try{Files.write(tmp,(Instant.EPOCH+"\n"+raw).getBytes(StandardCharsets.UTF_8));Files.move(tmp,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}finally{Files.deleteIfExists(tmp);}
  return new Snapshot(fresh,true,"Arquivo importado; confirmar data e autenticidade na fonte");
 }
 public static synchronized Snapshot load(Path path,Instant now,Download download)throws IOException{
  NationalPlazaCatalog.Catalog old=null;
  try{old=read(path);}catch(IOException|RuntimeException ignored){}
  if(old!=null&&old.retrievedAt().isAfter(now))old=null;
  if(old!=null&&!old.retrievedAt().isAfter(now)&&Duration.between(old.retrievedAt(),now).compareTo(Duration.ofDays(30))<0)return new Snapshot(old,false,"Cache local");
  try{
   String raw=download.get();var fresh=validate(raw,now);
   if(old!=null&&fresh.plazas().size()<old.plazas().size()*0.8)throw new IOException("Redução abrupta; investigar");
   Path parent=path.toAbsolutePath().getParent();Files.createDirectories(parent);
   Path tmp=Files.createTempFile(parent,"plazas-",".tmp");
   try{Files.write(tmp,(now+"\n"+raw).getBytes(StandardCharsets.UTF_8));Files.move(tmp,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}finally{Files.deleteIfExists(tmp);}
   return new Snapshot(fresh,false,"Base atualizada");
  }catch(IOException|RuntimeException e){
   if(old!=null)return new Snapshot(old,true,"Atualização indisponível; base anterior");
   // Keep regional route discovery useful when ANTT is temporarily
   // unavailable. This is deliberately marked stale and is not a complete
   // national catalog, so downstream emission remains conservative.
   return new Snapshot(RegionalPlazaCatalog.fallback(now),true,"ANTT indisponível; catálogo regional parcial");
  }
 }
}
