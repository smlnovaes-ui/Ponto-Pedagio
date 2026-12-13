package br.com.pontopedagio.core;
import java.util.*;
/** Import a prepared regional public address index. Exact number and municipality required; no city-centroid fallback. */
public final class LocalAddressIndex{
 private LocalAddressIndex(){}
 public record Index(String source,String release,List<AddressResolver.Entry> entries,int rejected){public Index{entries=List.copyOf(entries);}}
 public static Index parse(String csv,String source,String release){
  if(csv==null||csv.length()>8_000_000||source==null||!source.startsWith("https://")||release==null||release.isBlank())throw new IllegalArgumentException("Índice sem procedência");
  var rows=NationalPlazaCatalog.csv(csv.replaceFirst("^\\uFEFF",""),';');
  if(rows.isEmpty()||!rows.get(0).equals(List.of("street","number","city","uf","lat","lon")))throw new IllegalArgumentException("Formato do índice inválido");
  var entries=new ArrayList<AddressResolver.Entry>();int bad=0;
  for(int i=1;i<rows.size();i++){var r=rows.get(i);try{
   if(r.size()!=6||r.get(0).isBlank()||!r.get(1).matches("[0-9]+[A-Za-z]?")||r.get(2).isBlank()||!r.get(3).matches("[A-Z]{2}"))throw new IllegalArgumentException("Endereço");
   var point=new GeoRouteMatcher.Coordinate(Double.parseDouble(r.get(4)),Double.parseDouble(r.get(5)));
   if(point.lat()< -34||point.lat()>6||point.lon()< -74||point.lon()>-28)throw new IllegalArgumentException("Coordenada");
   entries.add(new AddressResolver.Entry(r.get(0)+" "+r.get(1),r.get(2),r.get(3),point,source+" @ "+release));
  }catch(RuntimeException e){bad++;}}
  return new Index(source,release,entries,bad);
 }
 public static AddressResolver.Result resolve(Index index,GeocodingClient.Query query){return AddressResolver.resolve(query.street(),query.city(),query.uf(),index.entries());}
}
