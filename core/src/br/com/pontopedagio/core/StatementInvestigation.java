package br.com.pontopedagio.core;
import java.util.*;
import java.net.URI;
import java.io.IOException;

/** Coordinates statement geography -> official source discovery; no automatic tariff approval. */
public final class StatementInvestigation {
 private StatementInvestigation(){}
 public interface Provider {
  NationalPlazaCatalog.Catalog catalog()throws IOException;
  SourceDiscovery.Page directory()throws IOException;
  SourceDiscovery.Page concession(SourceDiscovery.Link link)throws IOException;
 }
 public static final Provider PUBLIC=new Provider(){
  public NationalPlazaCatalog.Catalog catalog()throws IOException{return NationalPlazaCatalog.fetch();}
  public SourceDiscovery.Page directory()throws IOException{return SourceDiscovery.fetchDirectory();}
  public SourceDiscovery.Page concession(SourceDiscovery.Link link)throws IOException{return SourceDiscovery.fetchConcession(link);}
 };
 public enum Status { DISCOVERED, NOT_FOUND, AMBIGUOUS, UNAVAILABLE, LIMIT }
 public record Discovery(String concession,Status status,List<SourceDiscovery.Link> sources,String reason){public Discovery{sources=List.copyOf(sources);}}
 public record Result(List<StatementGeography.Result> matches,List<Discovery> discoveries){public Result{matches=List.copyOf(matches);discoveries=List.copyOf(discoveries);}}
 public static Result investigate(List<Extractor.Transaction> selected,Provider provider)throws IOException{
  return investigate(selected,provider,null);
 }
 public static Result investigate(List<Extractor.Transaction> selected,Provider provider,SupervisedLearning learning)throws IOException{
  return investigate(selected,provider,learning,null);
 }
 public static Result investigate(List<Extractor.Transaction> selected,Provider provider,SupervisedLearning learning,SupervisedLearning automatic)throws IOException{
  return investigate(selected,provider,learning,automatic,null);
 }
 public static Result investigate(List<Extractor.Transaction> selected,Provider provider,SupervisedLearning learning,SupervisedLearning automatic,AdaptiveMemory memory)throws IOException{
  Objects.requireNonNull(provider);if(selected.isEmpty())return new Result(List.of(),List.of());
  var catalog=provider.catalog();if(automatic!=null)try{automatic.revalidateAutomatic(catalog);}catch(IOException|RuntimeException ignored){}var matches=new ArrayList<StatementGeography.Result>();var names=new LinkedHashMap<String,String>();
  for(var t:selected){var r=StatementGeography.match(t,catalog);if(automatic!=null)try{automatic.observe(t,catalog);}catch(IOException|RuntimeException ignored){}if(learning!=null&&(r.status()==StatementGeography.Status.GENERIC||r.status()==StatementGeography.Status.NOT_FOUND))try{var hints=learning.suggest(t,catalog);if(!hints.isEmpty())r=new StatementGeography.Result(t.id(),StatementGeography.Status.AMBIGUOUS,hints,"Alias revisado anteriormente; confirmar identidade e vigência.");}catch(IOException|RuntimeException ignored){}if(automatic!=null&&(r.status()==StatementGeography.Status.GENERIC||r.status()==StatementGeography.Status.NOT_FOUND))try{var hints=automatic.suggestAutomatic(t,catalog);if(!hints.isEmpty())r=new StatementGeography.Result(t.id(),StatementGeography.Status.AMBIGUOUS,hints,"Sugestão aprendida automaticamente; confirmar identidade e vigência.");}catch(IOException|RuntimeException ignored){}matches.add(r);if(memory!=null)memory.geography(r);for(var p:r.candidates())names.putIfAbsent(NationalPlazaCatalog.norm(p.concession()),p.concession());}
  return new Result(matches,discoverConcessions(names.values(),provider,memory));
 }
 public static List<Discovery> discoverConcessions(Collection<String> concessions,Provider provider,AdaptiveMemory memory){
  var names=new LinkedHashMap<String,String>();for(String name:concessions)names.putIfAbsent(NationalPlazaCatalog.norm(name),name);
  if(names.isEmpty())return List.of();
  var out=new ArrayList<Discovery>();SourceDiscovery.Page directory;
  try{directory=provider.directory();}catch(IOException|RuntimeException e){
   for(String name:names.values()){
    if(RegionalPlazaCatalog.isRegional(name))out.add(new Discovery(name,Status.DISCOVERED,RegionalPlazaCatalog.officialLinks(),"Fontes estaduais e da concessionária identificadas; diretório federal indisponível"));
    else out.add(new Discovery(name,Status.UNAVAILABLE,List.of(),"Diretório indisponível; tentar novamente"));
   }
   return List.copyOf(out);
  }
  var cache=new HashMap<URI,Discovery>();int requests=0;
  var ordered=new ArrayList<>(names.values());
  if(memory!=null)ordered.sort(Comparator.comparingInt((String name)->{try{var l=SourceDiscovery.concessions(directory,name);return l.size()==1?memory.sourceRank(l.get(0).url()):0;}catch(RuntimeException ex){return 0;}}).reversed());
  for(String name:ordered){
   if(RegionalPlazaCatalog.isRegional(name)){
    var regional=RegionalPlazaCatalog.officialLinks();
    out.add(new Discovery(name,Status.DISCOVERED,regional,"Fontes estaduais e da concessionária identificadas; tarifa e vigência ainda não validadas"));
    continue;
   }
   List<SourceDiscovery.Link> links;
   try{links=SourceDiscovery.concessions(directory,name);}catch(RuntimeException e){out.add(new Discovery(name,Status.UNAVAILABLE,List.of(),"Formato do diretório não reconhecido"));continue;}
   if(links.isEmpty()){out.add(new Discovery(name,Status.NOT_FOUND,List.of(),"Sem correspondência federal; investigar alias, histórico ou jurisdição"));continue;}
   if(links.size()!=1){out.add(new Discovery(name,Status.AMBIGUOUS,links,"Mais de uma concessão correspondente; investigar vigência"));continue;}
   var link=links.get(0);var prior=cache.get(link.url());
   if(prior!=null){out.add(new Discovery(name,prior.status(),prior.sources(),prior.reason()));continue;}
   if(requests>=8){out.add(new Discovery(name,Status.LIMIT,List.of(),"Limite de consultas desta rodada"));continue;}
   requests++;
   Discovery found;
   try{var page=provider.concession(link);var sources=SourceDiscovery.sources(page,link);found=new Discovery(name,sources.isEmpty()?Status.NOT_FOUND:Status.DISCOVERED,sources,sources.isEmpty()?"Página sem fontes reconhecidas":"Fontes candidatas; vigência e tarifa não validadas");}
   catch(IOException|RuntimeException e){found=new Discovery(name,Status.UNAVAILABLE,List.of(),"Página indisponível ou formato não reconhecido");}
   if(memory!=null)memory.sourceOutcome(link.url(),found.status()==Status.DISCOVERED);cache.put(link.url(),found);out.add(found);
  }
  return List.copyOf(out);
 }
}
