import br.com.pontopedagio.core.*;
import java.math.BigDecimal;
import java.nio.file.*;
import java.time.*;
import java.util.*;

/** Generate the APK seed from an ANTT datastore response and an audited TSV. */
public class BuildCatalogSeed {
 public static void main(String[] args) throws Exception {
  if (args.length != 4) throw new IllegalArgumentException("ANTT.json tarifas.tsv collected-at asset");
  var at=Instant.parse(args[2]);
  var inventory=NationalPlazaCatalog.parseOfficialSnapshot(Files.readString(Path.of(args[0])),at);
  if(inventory.plazas().size()<200)throw new IllegalArgumentException("Inventário ANTT truncado: "+inventory.plazas().size()+" registros, "+inventory.rejected()+" rejeitados");
  var federal=NationalTollCatalog.fromAntt(inventory,NationalPlazaCatalog.DATASTORE_API_URL);
  var tolls=new ArrayList<>(federal.tolls());
  // As duas entradas direcionais no inventário referem-se à mesma praça oficial P6.
  tolls.removeIf(t->t.uf().equals("SP")&&t.road().equals("BR-116")&&
      t.name().toLowerCase(Locale.ROOT).startsWith("moreira césar"));
  for(var line:Files.readAllLines(Path.of(args[1]))){
   if(line.isBlank()||line.startsWith("#"))continue;
   var f=line.split("\t",-1);
   if(f.length!=11)throw new IllegalArgumentException("Tarifário auditado inválido");
   var tariffs=new LinkedHashMap<String,BigDecimal>();
   for(var p:f[9].split(",")){var kv=p.split("=",2);tariffs.put("categoria_"+kv[0],new BigDecimal(kv[1]));}
   tolls.add(new NationalTollCatalog.Toll(f[0],f[1],f[2],f[3],f[4],f[5],Integer.parseInt(f[6]),f[7],
     "Bidirecional","Praça física","Ativo",tariffs,LocalDate.parse(f[8]),null,
     f[7].equals("ANTT")?NationalTollCatalog.SourceKind.OFFICIAL_ANTT:NationalTollCatalog.SourceKind.OFFICIAL_OPERATOR,f[10],at));
  }
  var ufs=new HashSet<String>(); tolls.forEach(t->ufs.add(t.uf()));
  Files.writeString(Path.of(args[3]),NationalTollCatalog.encode(new NationalTollCatalog.Catalog(tolls,at,0,ufs)));
 }
}
