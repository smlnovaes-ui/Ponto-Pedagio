package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;

public class NationalCatalogStorageTest {
 static int n;static void ok(boolean value){if(!value)throw new AssertionError("falha "+n);n++;}
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("ponto-rota-catalog-");
  try{
   var toll=new NationalTollCatalog.Toll("p1","Praça","RioSP","BR-116","SP","Cidade",1000,"-23.3","-46.0","ANTT","Crescente","Praça física","Ativa",Map.of("categoria_1",new BigDecimal("4.60")),null,null,NationalTollCatalog.SourceKind.OFFICIAL_ANTT,"https://fonte",Instant.EPOCH);
   var catalog=new NationalTollCatalog.Catalog(List.of(toll),Instant.EPOCH,0,Set.of("SP"));
   Path target=dir.resolve(NationalCatalogStorage.FILE_NAME);
   NationalCatalogStorage.writeAtomically(target,catalog);
   var restored=NationalCatalogStorage.load(target);
   ok(restored.tolls().size()==1);
   ok(restored.tolls().get(0).carTariff().equals(new BigDecimal("4.60")));
   var quality=NationalCatalogQuality.inspect(catalog,java.time.LocalDate.of(2026,12,17));
   var manifest=NationalCatalogManifest.create(catalog,quality,List.of(NationalCatalogManifest.receipt("fonte",NationalTollCatalog.SourceKind.OFFICIAL_ANTT,"https://fonte","raw",true,1,"ok")),Instant.EPOCH);
   NationalCatalogStorage.writeBundleAtomically(target,catalog,manifest);
   ok(NationalCatalogStorage.loadManifest(target).orElseThrow().version().equals(manifest.version()));
   Files.writeString(target,"inválido");
   ok(NationalCatalogStorage.load(target).tolls().isEmpty());
   ok(NationalCatalogStorage.loadManifest(target).isEmpty());
  }finally{
   try(var paths=Files.walk(dir)){paths.sorted(Comparator.reverseOrder()).forEach(p->{try{Files.deleteIfExists(p);}catch(Exception ignored){}});}
  }
  System.out.println(n+" verificações do armazenamento local do catálogo aprovadas");
 }
}
