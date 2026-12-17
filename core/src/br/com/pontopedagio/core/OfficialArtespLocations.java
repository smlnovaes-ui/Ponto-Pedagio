package br.com.pontopedagio.core;

import java.util.*;

/** Geographic evidence extracted from ARTESP concession KMZ files. Tariffs retain their own source. */
public final class OfficialArtespLocations {
 public record Evidence(String id,String name,String concession,String road,String uf,int km,
                        String lat,String lon,String url,String sha256){}
 public record Result(NationalTollCatalog.Catalog catalog,int updated,int conflicts){}
 private final Map<String,Evidence> evidence;
 private OfficialArtespLocations(Map<String,Evidence> evidence){this.evidence=Map.copyOf(evidence);}

 public static OfficialArtespLocations parse(String tsv){
  if(tsv==null||tsv.length()>2_000_000)throw new IllegalArgumentException("Evidência ARTESP inválida");
  String[] lines=tsv.split("\\R");var rows=new LinkedHashMap<String,Evidence>();
  if(lines.length==0||!lines[0].equals("id\tnome\tconcessao\trodovia\tuf\tmetros\tlatitude\tlongitude\turl\tsha256"))
   throw new IllegalArgumentException("Cabeçalho ARTESP inválido");
  for(int i=1;i<lines.length;i++){
   if(lines[i].isBlank())continue;
   String[] f=lines[i].split("\\t",-1);
   if(f.length!=10||!f[4].equals("SP")||!f[8].startsWith("https://dadosabertos.artesp.sp.gov.br/")||!f[9].matches("[0-9a-f]{64}"))
    throw new IllegalArgumentException("Evidência ARTESP inválida na linha "+(i+1));
   var e=new Evidence(f[0],f[1],f[2],f[3],f[4],Integer.parseInt(f[5]),f[6],f[7],f[8],f[9]);
   if(e.id().isBlank()||e.km()<0||!valid(e.lat(),true)||!valid(e.lon(),false)||rows.putIfAbsent(e.id(),e)!=null)
    throw new IllegalArgumentException("Coordenada ou identidade ARTESP inválida");
  }
  return new OfficialArtespLocations(rows);
 }
 public Optional<Evidence> find(NationalTollCatalog.Toll t){
  var e=evidence.get(t.id());
  if(e!=null&&matches(e,t))return Optional.of(e);
  var matches=evidence.values().stream().filter(row->matches(row,t)).toList();
  return matches.size()==1?Optional.of(matches.get(0)):Optional.empty();
 }
 private static boolean matches(Evidence e,NationalTollCatalog.Toll t){
  return NationalPlazaCatalog.norm(e.name()).equals(NationalPlazaCatalog.norm(t.name()))&&
   NationalPlazaCatalog.norm(e.concession()).equals(NationalPlazaCatalog.norm(t.concession()))&&
   e.road().equals(t.road())&&e.uf().equals(t.uf())&&e.km()==t.kmMeters();
 }
 public Result apply(NationalTollCatalog.Catalog catalog){
  var rows=new ArrayList<NationalTollCatalog.Toll>();int updated=0,conflicts=0;
  for(var t:catalog.tolls()){
   var match=find(t);
   if(match.isPresent()&&TollSemantics.active(t)&&TollSemantics.kind(t)==TollSemantics.Kind.PHYSICAL){
    var e=match.get();boolean located=valid(t.latitude(),true)&&valid(t.longitude(),false);
    if(located&&distance(t.latitude(),t.longitude(),e.lat(),e.lon())>3000){conflicts++;rows.add(t);continue;}
    if(!located||precision(t.latitude())<4||precision(t.longitude())<4){
     t=new NationalTollCatalog.Toll(t.id(),t.name(),t.concession(),t.road(),t.uf(),t.municipality(),t.kmMeters(),
      e.lat(),e.lon(),t.regulator(),t.direction(),t.type(),t.status(),t.tariffs(),t.validFrom(),t.validTo(),
      t.sourceKind(),t.sourceUrl(),t.retrievedAt());updated++;
    }
   }
   rows.add(t);
  }
  return new Result(new NationalTollCatalog.Catalog(rows,catalog.retrievedAt(),catalog.rejected(),catalog.coveredUfs()),updated,conflicts);
 }
 private static int precision(String s){int dot=Math.max(s.lastIndexOf('.'),s.lastIndexOf(','));return dot<0?0:s.length()-dot-1;}
 private static boolean valid(String s,boolean lat){
  try{double v=Double.parseDouble(s.replace(',','.'));return Double.isFinite(v)&&Math.abs(v)<=(lat?90:180);}
  catch(RuntimeException ex){return false;}
 }
 private static double distance(String a,String b,String c,String d){
  double lat1=Math.toRadians(Double.parseDouble(a.replace(',','.'))),lat2=Math.toRadians(Double.parseDouble(c)),
   dl=lat2-lat1,dn=Math.toRadians(Double.parseDouble(d)-Double.parseDouble(b.replace(',','.')));
  double h=Math.pow(Math.sin(dl/2),2)+Math.cos(lat1)*Math.cos(lat2)*Math.pow(Math.sin(dn/2),2);
  return 12742000*Math.asin(Math.min(1,Math.sqrt(h)));
 }
}
