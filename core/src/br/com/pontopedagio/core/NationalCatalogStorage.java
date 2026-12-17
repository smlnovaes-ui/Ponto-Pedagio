package br.com.pontopedagio.core;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.List;

/** Atomic local persistence shared by Ponto Rota and its offline simulations. */
public final class NationalCatalogStorage {
 private NationalCatalogStorage(){}
 public static final String FILE_NAME="national-toll-catalog-v1.snapshot";
 private static final int MAX_BYTES=16_000_000;

 public static NationalTollCatalog.Catalog load(Path file){
  if(file==null||!Files.isRegularFile(file))return empty();
  try{
   if(Files.size(file)>MAX_BYTES)throw new IOException("snapshot extensa");
   return NationalTollCatalog.decode(new String(Files.readAllBytes(file),StandardCharsets.UTF_8));
  }catch(Exception ignored){return empty();}
 }
 public static void writeAtomically(Path target,NationalTollCatalog.Catalog catalog)throws IOException{
  if(target==null||catalog==null)throw new IllegalArgumentException("catálogo ou destino ausente");
  Path absolute=target.toAbsolutePath();Path dir=absolute.getParent();
  if(dir==null)throw new IOException("diretório ausente");
  Files.createDirectories(dir);
  Path temporary=Files.createTempFile(dir,"national-toll-",".tmp");
  try{
   Files.write(temporary,NationalTollCatalog.encode(catalog).getBytes(StandardCharsets.UTF_8),StandardOpenOption.TRUNCATE_EXISTING);
   try{Files.move(temporary,absolute,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
   catch(AtomicMoveNotSupportedException ex){Files.move(temporary,absolute,StandardCopyOption.REPLACE_EXISTING);}
  }finally{Files.deleteIfExists(temporary);}
 }
 public static NationalTollCatalog.Catalog empty(){return new NationalTollCatalog.Catalog(List.of(),java.time.Instant.EPOCH,0,java.util.Set.of());}
}
