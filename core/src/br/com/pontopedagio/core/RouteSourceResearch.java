package br.com.pontopedagio.core;

import java.io.IOException;
import java.net.URI;
import java.util.*;

/** Online source discovery for the actual route tasks. Findings remain candidates. */
public final class RouteSourceResearch {
 private RouteSourceResearch() {}
 public enum Jurisdiction { FEDERAL, STATE, UNKNOWN }
 public record Visit(String uf,String concession,URI source,List<URI> candidates,String status) {
  public Visit { candidates=List.copyOf(candidates); }
 }
 public record Result(List<StatementInvestigation.Discovery> federal,
                      List<TariffInvestigation.Finding> tariffs,List<Visit> state,List<Visit> operators) {
  public Result { federal=List.copyOf(federal);tariffs=List.copyOf(tariffs);state=List.copyOf(state);operators=List.copyOf(operators); }
 }
 private static String norm(String s){return NationalPlazaCatalog.norm(s==null?"":s);}
 public static Jurisdiction jurisdiction(NationalTollCatalog.Toll t){
  String r=norm(t.regulator()).replace('_',' ');
  if(r.equals("antt")||r.contains("agencia nacional de transportes terrestres"))return Jurisdiction.FEDERAL;
  if(r.contains("artesp")||r.contains("agetransp")||r.contains("artemig")||
     r.contains("agepar")||r.equals("estadual")||r.contains("regulacao estadual"))return Jurisdiction.STATE;
  if(t.sourceKind()==NationalTollCatalog.SourceKind.OFFICIAL_STATE)return Jurisdiction.STATE;
  return Jurisdiction.UNKNOWN;
 }
 // Reviewed official starting pages already used by OfficialSources. A direct
 // tariff page can still be consulted when the ANTT directory is unavailable.
 static List<SourceDiscovery.Link> federalFallback(String concession){
  String n=norm(concession).replace("_","");
  String root;
  if(Set.of("riosp","ccrriosp","motivariosp").contains(n))
   root=URI.create(OfficialSources.Source.ANTT_RIOSP.url).toString().replaceFirst("/tarifas-de-pedagio$","");
  else if(Set.of("riominas","ecoriominas","ecoviasriominas").contains(n))
   root=URI.create(OfficialSources.Source.ANTT_RIOMINAS.url).toString().replaceFirst("/revisoes-e-reajustes/tarifas-de-pedagios$","");
  else return List.of();
  String url=n.contains("minas")?OfficialSources.Source.ANTT_RIOMINAS.url:OfficialSources.Source.ANTT_RIOSP.url;
  var link=new SourceDiscovery.Link("Tarifas de Pedágio",URI.create(url),SourceDiscovery.Kind.TARIFF,
    URI.create(root),SourceDiscovery.ContractStatus.UNCONFIRMED);
  return SourceDiscovery.tariffLink(link)?List.of(link):List.of();
 }
 public static Result investigate(Collection<NationalTollCatalog.Toll> tasks,
    StatementInvestigation.Provider federalProvider,TariffInvestigation.Provider tariffProvider,
    StateResearch.Transport stateTransport){
  return investigate(tasks,federalProvider,tariffProvider,stateTransport,OfficialSources::fetch);
 }
 public interface OperatorTransport { OfficialSources.Retrieved get(OfficialSources.Source source)throws IOException; }
 public static Result investigate(Collection<NationalTollCatalog.Toll> tasks,
    StatementInvestigation.Provider federalProvider,TariffInvestigation.Provider tariffProvider,
    StateResearch.Transport stateTransport,OperatorTransport operatorTransport){
  var federalNames=new LinkedHashSet<String>();
  var states=new LinkedHashMap<String,LinkedHashSet<String>>();
  for(var t:tasks){
   var j=jurisdiction(t);
   if(j!=Jurisdiction.STATE&&!t.concession().isBlank())federalNames.add(t.concession());
   if(j!=Jurisdiction.FEDERAL&&!t.concession().isBlank()&&Set.of("SP","RJ","MG","PR").contains(t.uf()))
    states.computeIfAbsent(t.uf(),k->new LinkedHashSet<>()).add(t.concession());
  }
  var sources=new ArrayList<>(StatementInvestigation.discoverConcessions(federalNames,federalProvider,null));
  var findings=new ArrayList<>(TariffInvestigation.investigate(new StatementInvestigation.Result(List.of(),sources),tariffProvider));
  // Try a separately known official page only when discovery or reading failed.
  // A conflict or ambiguous concession remains pending.
  for(var d:sources){
   if(d.status()==StatementInvestigation.Status.AMBIGUOUS)continue;
   boolean read=d.sources().stream().filter(l->l.kind()==SourceDiscovery.Kind.TARIFF)
    .anyMatch(l->findings.stream().anyMatch(f->f.link().url().equals(l.url())&&!f.candidates().isEmpty()));
   if(read)continue;
   for(var link:federalFallback(d.concession())){
    if(findings.stream().anyMatch(f->f.link().url().equals(link.url()))) {
     // The same URL was already tried; do not disguise a failed read as a new source.
     continue;
    }
    findings.addAll(TariffInvestigation.investigate(new StatementInvestigation.Result(List.of(),List.of(
      new StatementInvestigation.Discovery(d.concession(),StatementInvestigation.Status.DISCOVERED,List.of(link),"Página oficial cadastrada"))),tariffProvider));
   }
  }
  var operators=new ArrayList<Visit>();
  for(String name:federalNames){
   String n=norm(name).replace("_","");
   OfficialSources.Source source=switch(n){
    case "riosp","ccrriosp","motivariosp" -> OfficialSources.Source.MOTIVA_RIOSP;
    case "riominas","ecoriominas","ecoviasriominas" -> OfficialSources.Source.ECOVIAS_RIOMINAS;
    default -> null;
   };
   if(source==null)continue;
   URI uri=URI.create(source.url);
   try{
    var page=operatorTransport.get(source);
    if(page==null||page.source()!=source||page.html()==null||page.html().isBlank())
     throw new IOException("Página inválida");
    operators.add(new Visit("",name,uri,List.of(),"Página da concessionária consultada; conteúdo ainda exige conferência"));
   }catch(IOException|RuntimeException e){
    operators.add(new Visit("",name,uri,List.of(),"Página da concessionária indisponível"));
   }
  }
  var visits=new ArrayList<Visit>();
  for(var entry:states.entrySet()){
   String uf=entry.getKey();
   if(uf.equals("SP")){
    URI seed=URI.create("https://www.artesp.sp.gov.br/artesp/setor-regulado/rodovia/pedagios");
    try{
     var f=StateResearch.discover(seed,stateTransport.get(seed));
     visits.add(new Visit(uf,String.join(", ",entry.getValue()),seed,f.candidates(),f.status()));
    }catch(IOException|RuntimeException e){visits.add(new Visit(uf,String.join(", ",entry.getValue()),seed,List.of(),"Fonte indisponível"));}
    continue;
   }
   var state=StateTariffReader.State.valueOf(uf);
   for(String index:state.indexes){
    // RJ operator pages are selected only for concessions present on this route.
    if(uf.equals("RJ")&&index.contains("/operadoras/")){
     String slug=index.endsWith("vialagos")?"via_lagos":"rota_116";
     if(entry.getValue().stream().noneMatch(n->norm(n).replace("ccr_","").equals(slug)))continue;
    }
    URI uri=URI.create(index);
    try{
     String html=stateTransport.get(uri);
     var d=StateTariffReader.discover(state,uri,html);
     var links=d.candidates().stream().map(StateTariffReader.Candidate::url).toList();
     visits.add(new Visit(uf,String.join(", ",entry.getValue()),uri,links,
       d.truncated()?"Busca limitada; conferência pendente":links.isEmpty()?"Sem documento reconhecido":"Documentos candidatos; conferir identidade e vigência"));
     if(uf.equals("MG"))for(URI detail:StateTariffReader.mgDetails(uri,html)){
      try{
       var nested=StateTariffReader.discover(state,detail,stateTransport.get(detail));
       visits.add(new Visit(uf,String.join(", ",entry.getValue()),detail,
        nested.candidates().stream().map(StateTariffReader.Candidate::url).toList(),
        nested.truncated()?"Busca limitada; conferência pendente":"Documento candidato; conferir identidade e vigência"));
      }catch(IOException|RuntimeException e){
       visits.add(new Visit(uf,String.join(", ",entry.getValue()),detail,List.of(),"Fonte indisponível"));
      }
     }
    }catch(IOException|RuntimeException e){visits.add(new Visit(uf,String.join(", ",entry.getValue()),uri,List.of(),"Fonte indisponível"));}
   }
  }
  return new Result(sources,findings,visits,operators);
 }
}
