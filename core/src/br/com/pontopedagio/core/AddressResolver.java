package br.com.pontopedagio.core;
import java.util.*;
/** Local, source-attributed exact address resolution; never guesses a city centre for an address. */
public final class AddressResolver {
 private AddressResolver(){}
 public record Entry(String address,String municipality,String uf,GeoRouteMatcher.Coordinate point,String source){
  public Entry{for(String s:List.of(address,municipality,uf,source))if(s.isBlank())throw new IllegalArgumentException("Endereço incompleto");Objects.requireNonNull(point);}
 }
 public enum Status{ UNIQUE, AMBIGUOUS, NOT_FOUND }
 public record Result(Status status,List<Entry> candidates){public Result{candidates=List.copyOf(candidates);}}
 public static Result resolve(String address,String municipality,String uf,List<Entry> index){
  String q=StatementGeography.normalize(address);
  if(q.isBlank()||municipality.isBlank()||uf.isBlank())return new Result(Status.NOT_FOUND,List.of());
  var matches=index.stream().filter(x->StatementGeography.normalize(x.address()).equals(q)&&x.uf().equalsIgnoreCase(uf)&&GeographicKnowledge.compatible(municipality,x.municipality(),uf)).distinct().collect(java.util.stream.Collectors.toList());
  return new Result(matches.isEmpty()?Status.NOT_FOUND:matches.size()==1?Status.UNIQUE:Status.AMBIGUOUS,matches);
 }
}
