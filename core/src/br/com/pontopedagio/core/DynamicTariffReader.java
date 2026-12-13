package br.com.pontopedagio.core;
import java.util.*;
import java.net.URI;
import java.time.Instant;
/** Dynamic source adapter. Raw numbers remain candidates, with no inferred validity or plaza identity. */
public final class DynamicTariffReader {
 private DynamicTariffReader(){}
 public record Candidate(URI source,URI concessionPage,Instant fetchedAt,String tableHash,int tableNumber,int plazaNumber,long cents,String rawCell){}
 public record Result(List<Candidate> candidates,List<String> warnings){public Result{candidates=List.copyOf(candidates);warnings=List.copyOf(warnings);}}
 public static Result parse(SourceDiscovery.Link link,SourceDiscovery.Page page){
  if(!SourceDiscovery.tariffLink(link)||!link.url().equals(page.url()))throw new IllegalArgumentException("Fonte tarifária incorreta");
  var raw=AnttTableReader.parseRaw(page.html(),page.fetchedAt());var out=new ArrayList<Candidate>();
  for(var c:raw.candidates())out.add(new Candidate(page.url(),link.discoveredFrom(),c.fetchedAt(),c.tableHash(),c.tableNumber(),c.plazaNumber(),c.cents(),c.rawCell()));
  return new Result(out,raw.warnings());
 }
}
