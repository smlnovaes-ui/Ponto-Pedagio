package br.com.pontopedagio.core;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Atomic local persistence shared by Ponto Rota and its offline simulations. */
public final class NationalCatalogStorage {
 private NationalCatalogStorage(){}
 public static final String FILE_NAME="national-toll-catalog-v1.snapshot";
 public static final String MANIFEST_FILE_NAME="national-toll-catalog-v1.manifest";
 private static final int MAX_BYTES=16_000_000;
 private static final int MAX_MANIFEST_BYTES=1_000_000;

 public static NationalTollCatalog.Catalog load(Path file){
  if(file==null||!Files.isRegularFile(file))return empty();
  try{
   if(Files.size(file)>MAX_BYTES)throw new IOException("snapshot extensa");
   return NationalTollCatalog.decode(new String(Files.readAllBytes(file),StandardCharsets.UTF_8));
  }catch(Exception ignored){return empty();}
 }
 public static Optional<NationalCatalogManifest.Snapshot> loadManifest(Path catalogFile){
  if(catalogFile==null)return Optional.empty();
  Path manifest=manifestPath(catalogFile);
  if(!Files.isRegularFile(manifest))return Optional.empty();
  try{
   if(Files.size(manifest)>MAX_MANIFEST_BYTES)throw new IOException("manifesto extenso");
   NationalCatalogManifest.Snapshot decoded=NationalCatalogManifest.decode(new String(Files.readAllBytes(manifest),StandardCharsets.UTF_8));
   NationalTollCatalog.Catalog catalog=load(catalogFile);
   return NationalCatalogManifest.matches(decoded,catalog)?Optional.of(decoded):Optional.empty();
  }catch(Exception ignored){return Optional.empty();}
 }
 public static Path manifestPath(Path catalogFile){
  if(catalogFile==null)throw new IllegalArgumentException("destino ausente");
  Path absolute=catalogFile.toAbsolutePath();
  return absolute.resolveSibling(MANIFEST_FILE_NAME);
 }
 public static void writeAtomically(Path target,NationalTollCatalog.Catalog catalog)throws IOException{
  if(target==null||catalog==null)throw new IllegalArgumentException("catálogo ou destino ausente");
  writeTextAtomically(target,NationalTollCatalog.encode(catalog));
 }
 public static void writeBundleAtomically(Path target,NationalTollCatalog.Catalog catalog,NationalCatalogManifest.Snapshot manifest)throws IOException{
  if(target==null||catalog==null||manifest==null)throw new IllegalArgumentException("catálogo, manifesto ou destino ausente");
  if(!NationalCatalogManifest.matches(manifest,catalog))throw new IllegalArgumentException("manifesto não corresponde ao catálogo");
  writeTextAtomically(target,NationalTollCatalog.encode(catalog));
  writeTextAtomically(manifestPath(target),NationalCatalogManifest.encode(manifest));
 }
 public static NationalTollCatalog.Catalog empty(){return new NationalTollCatalog.Catalog(List.of(),java.time.Instant.EPOCH,0,Set.of());}

 private static void writeTextAtomically(Path target,String text)throws IOException{
  Path absolute=target.toAbsolutePath();Path dir=absolute.getParent();
  if(dir==null)throw new IOException("diretório ausente");
  Files.createDirectories(dir);
  Path temporary=Files.createTempFile(dir,"national-toll-",".tmp");
  try{
   Files.write(temporary,text.getBytes(StandardCharsets.UTF_8),StandardOpenOption.TRUNCATE_EXISTING);
   try{Files.move(temporary,absolute,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
   catch(AtomicMoveNotSupportedException ex){Files.move(temporary,absolute,StandardCopyOption.REPLACE_EXISTING);}
  }finally{Files.deleteIfExists(temporary);}
 }
}
