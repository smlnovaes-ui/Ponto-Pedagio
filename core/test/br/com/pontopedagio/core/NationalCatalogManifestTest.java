package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

public class NationalCatalogManifestTest {
 static int n;static void ok(boolean value){if(!value)throw new AssertionError("falha "+n);n++;}
 public static void main(String[] args){
  var toll=new NationalTollCatalog.Toll("p1","Praça","Concessionária","BR-116","SP","Lorena",1000,"-22.7","-45.1","ANTT","Crescente","Praça física","Ativa",
   Map.of("categoria_1",new BigDecimal("4.60")),null,null,NationalTollCatalog.SourceKind.OFFICIAL_ANTT,"https://fonte",Instant.EPOCH);
  var catalog=new NationalTollCatalog.Catalog(List.of(toll),Instant.EPOCH,0,Set.of("SP"));
  var quality=NationalCatalogQuality.inspect(catalog,LocalDate.of(2026,12,17));
  var source=NationalCatalogManifest.receipt("antt",NationalTollCatalog.SourceKind.OFFICIAL_ANTT,"https://fonte","conteúdo",true,1,"ok");
  var snapshot=NationalCatalogManifest.create(catalog,quality,List.of(source),Instant.EPOCH);
  var restored=NationalCatalogManifest.decode(NationalCatalogManifest.encode(snapshot));
  ok(restored.version().equals(snapshot.version()));ok(restored.sources().size()==1);ok(restored.catalogSha256().matches("[0-9a-f]{64}"));
  ok(NationalCatalogManifest.matches(restored,catalog));
  ok(!NationalCatalogManifest.matches(restored,NationalCatalogStorage.empty()));
  ok(restored.shortSummary().contains("1 registros"));
  var prices=new LinkedHashMap<String,BigDecimal>();
  prices.put("categoria_9",new BigDecimal("41.40"));prices.put("categoria_2",new BigDecimal("9.20"));prices.put("categoria_1",new BigDecimal("4.60"));
  var multi=new NationalTollCatalog.Toll("p2","Praça 2","Concessionária","BR-116","SP","Lorena",2000,"-22.7","-45.1","ANTT","Decrescente","Praça física","Ativa",
   prices,LocalDate.of(2026,1,1),null,NationalTollCatalog.SourceKind.OFFICIAL_ANTT,"https://fonte",Instant.EPOCH);
  var multiCatalog=new NationalTollCatalog.Catalog(List.of(multi),Instant.EPOCH,0,Set.of("SP"));
  var encoded=NationalTollCatalog.encode(multiCatalog);
  var decoded=NationalTollCatalog.decode(encoded);
  ok(encoded.equals(NationalTollCatalog.encode(decoded)));
  var multiManifest=NationalCatalogManifest.create(multiCatalog,NationalCatalogQuality.inspect(multiCatalog,LocalDate.of(2026,12,17)),List.of(),Instant.EPOCH);
  ok(NationalCatalogManifest.matches(multiManifest,decoded));
  System.out.println(n+" verificações do manifesto de catálogo aprovadas");
 }
}
