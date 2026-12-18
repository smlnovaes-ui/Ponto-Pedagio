package br.com.pontopedagio.core;

import java.io.IOException;
import java.net.URI;
import java.time.LocalDate;
import java.util.*;
import java.util.regex.*;

/**
 * Search strategies taught through ChatGPT-assisted review. Each strategy
 * produces leads, never an approved tariff or a confirmed crossing.
 */
public final class TollResearchTraining {
 private TollResearchTraining(){}
 public enum Strategy { REGULATOR, OPERATOR, LINKED_DOCUMENTS, CATALOG_SOURCE, GEOGRAPHIC }
 public enum Outcome { LEADS_FOUND, NO_MATCH, SOURCE_UNAVAILABLE, LIMIT_REACHED }
 public record Task(NationalTollCatalog.Toll toll,List<String> gaps,LocalDate day){
  public Task{Objects.requireNonNull(toll);gaps=List.copyOf(gaps);Objects.requireNonNull(day);}
 }
 public record Step(Strategy strategy,URI url,int depth){}
 public record Page(URI url,String text,boolean html,byte[] bytes,java.time.Instant observed){
  public Page(URI url,String text,boolean html,byte[] bytes){this(url,text,html,bytes,java.time.Instant.now());}
  public Page{Objects.requireNonNull(observed);Objects.requireNonNull(url);Objects.requireNonNull(text);bytes=bytes.clone();}
  @Override public byte[] bytes(){return bytes.clone();}
 }
 public interface Fetcher { Page fetch(URI url)throws IOException; }
 public interface Reviewer { void inspect(Task task,Page page)throws IOException; }
 public record Lead(URI url,String reason){}
 public record Attempt(Strategy strategy,URI url,String result){}
 public record Result(Outcome outcome,List<Lead> leads,List<Attempt> attempts){
  public Result{leads=List.copyOf(leads);attempts=List.copyOf(attempts);}
 }
 private static String norm(String s){return RegulatoryActReader.normalized(s==null?"":s)
  .toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+"," ").strip();}
 private static boolean primary(String uf){return CoveragePriority.primary(uf);}
 /** Restrict traversal to registered public authorities and operators. */
 public static boolean allowed(URI u){
  if(u==null||u.toString().length()>2048||!TariffSourceMonitor.allowed(u))return false;
  String h=u.getHost().toLowerCase(Locale.ROOT);
  return switch(h){
   case "www.gov.br" -> u.getPath().startsWith("/antt/");
   case "anttlegis.antt.gov.br","www.artesp.sp.gov.br","artesp.sp.gov.br",
    "do-api-web-search.doe.sp.gov.br","dadosabertos.artesp.sp.gov.br","www.agetransp.rj.gov.br","agetransp.rj.gov.br",
    "artemig.mg.gov.br","novolitoral.com.br","www.novolitoral.com.br",
    "eprsuldeminas.com.br","rodovias.motiva.com.br","www.ecoviasriominas.com.br",
    "www.ecoviaslestepaulista.com.br","www.rotadasbandeiras.com.br","nova381.com" -> true;
   default -> false;
  };
 }
 private static boolean regulator(URI u){
  String h=u.getHost().toLowerCase(Locale.ROOT);
  return h.endsWith(".gov.br")||h.equals("anttlegis.antt.gov.br");
 }
 private static boolean geographic(Task task){
  return AgentPedagogy.focus(task.gaps())==AgentPedagogy.Focus.GEOGRAPHY;
 }
 private static List<String> sources(NationalTollCatalog.Toll t){
  String regulator=norm(t.regulator());
  var urls=new ArrayList<String>();
  if(t.id().startsWith("cnl-"))urls.add(ChatGptTollLessons.CNL_REGULATOR);
  if(regulator.contains("antt"))urls.add(SourceDiscovery.DIRECTORY);
  switch(t.uf()){
   case "SP" -> urls.add("https://www.artesp.sp.gov.br/artesp/setor-regulado/rodovia/pedagios");
   case "RJ" -> urls.addAll(StateTariffReader.State.RJ.indexes);
   case "MG" -> urls.addAll(StateTariffReader.State.MG.indexes);
   default -> {}
  }
  if(regulator.contains("antt")||regulator.isBlank())urls.add(SourceDiscovery.DIRECTORY);
  if(t.id().startsWith("cnl-")){urls.add(ChatGptTollLessons.CNL_OPERATOR);urls.add(ChatGptTollLessons.CNL_LOCATIONS);}
  if(norm(t.concession()).equals("epr sul de minas")){
   urls.add(ChatGptTollLessons.MINAS_OPERATOR);urls.add("https://eprsuldeminas.com.br/operacoes/");
  }
  return urls;
 }
 public static List<Task> tasks(NationalTollCatalog.Catalog c,LocalDate day){
  return tasks(c,day,null,List.of());
 }
 public static List<Task> tasks(NationalTollCatalog.Catalog c,LocalDate day,OfficialArtespLocations artesp,
                                List<FundamentalProofLedger.Proof> proofs){
  var foundations=new HashMap<String,FundamentalBase.Row>();
  for(var row:FundamentalBase.inspect(c,day,artesp,proofs).rows())foundations.putIfAbsent(row.id(),row);
  var out=new ArrayList<Task>();var ids=new HashSet<String>();
  for(var row:NationalCoverageAudit.inspect(c,day).rows()){
   var t=row.toll();
   if(!primary(t.uf())||!TollSemantics.active(t)||TollSemantics.kind(t)==TollSemantics.Kind.NON_CHARGE)continue;
   if(!ids.add(t.id()))continue;
   var gaps=new LinkedHashSet<>(row.gaps());
   var foundation=foundations.get(t.id());if(foundation!=null)gaps.addAll(FundamentalBase.researchGaps(foundation));
   if(!gaps.isEmpty())out.add(new Task(t,List.copyOf(gaps),day));
  }
  out.sort(Comparator.<Task,CoveragePriority.Rank>comparing(t->CoveragePriority.rank(t.toll()))
   .thenComparing(t->t.toll().uf()).thenComparing(t->t.toll().road())
   .thenComparingInt(t->t.toll().kmMeters()).thenComparing(t->t.toll().id()));
  return List.copyOf(out);
 }
 private static final Pattern LINK=Pattern.compile("(?is)<a\\b[^>]*?href\\s*=\\s*[\"']([^\"']+)[\"'][^>]*>(.*?)</a>");
 private static String plain(String s){return HtmlEntities.decode(s.replaceAll("(?is)<[^>]+>"," "));}
 private static int score(Task task,String raw){
  String n=norm(raw),road=norm(task.toll().road()),concession=norm(task.toll().concession());
  int score=0;
  if(!road.isBlank()&&n.contains(road))score+=5;
  if(!concession.isBlank()&&n.contains(concession))score+=6;
  if(n.matches(".*\\b(tarifa|tarifas|pedagio|pedagios|reajuste|deliberacao|resolucao|decisao)\\b.*"))score+=3;
  if(n.contains("suspens")||n.contains("restabelec"))score+=2;
  if(geographic(task)&&n.matches("(?s).*\\b(malha|georreferenciamento|coordenadas|localizacao|acessos|geografico|geoespacial)\\b.*"))score+=6;
  return score;
 }
 /** Links must remain on the same registered host as their parent. */
 static List<URI> links(Task task,Page page){
  if(!page.html())return List.of();
  var found=new LinkedHashMap<URI,Integer>();var m=LINK.matcher(page.text());
  while(m.find())try{
   URI u=page.url().resolve(HtmlEntities.decode(m.group(1))).normalize();
   if(u.getFragment()!=null)u=URI.create(u.toString().split("#",2)[0]);
   if(!allowed(u)||!u.getHost().equalsIgnoreCase(page.url().getHost())||u.equals(page.url()))continue;
   int score=score(task,plain(m.group(2))+" "+u.getPath());
   if(score>=3)found.merge(u,score,Math::max);
  }catch(RuntimeException ignored){}
  return found.keySet().stream().sorted(Comparator.<URI>comparingInt(found::get).reversed()
   .thenComparing(URI::toString)).limit(12).toList();
 }
 public static Result search(Task task,Fetcher fetcher,Reviewer reviewer,int budget){
  return search(task,fetcher,reviewer,budget,List.of());
 }
 /** Previous leads guide the next search, but never replace fresh validation. */
 public static Result search(Task task,Fetcher fetcher,Reviewer reviewer,int budget,List<URI> prior){
  return search(task,fetcher,reviewer,budget,prior,Map.of());
 }
 public static Result search(Task task,Fetcher fetcher,Reviewer reviewer,int budget,List<URI> prior,Map<Strategy,Integer> ranks){
  return search(task,fetcher,reviewer,budget,prior,ranks,Set.of());
 }
 public static Result search(Task task,Fetcher fetcher,Reviewer reviewer,int budget,List<URI> prior,Map<Strategy,Integer> ranks,Set<URI> cautions){
  if(budget<1||budget>12)throw new IllegalArgumentException("Limite de pesquisa inválido");
  var queue=new ArrayDeque<Step>();var scheduled=new HashSet<URI>();
  // Start with the responsible authority, then the catalog's evidence and
  // named operator. Secondary indexes are fallbacks, with room for linked acts.
  var candidates=new ArrayList<URI>();
  for(String s:sources(task.toll()))try{URI u=URI.create(s);if(allowed(u))candidates.add(u);}catch(RuntimeException ignored){}
  var seed=new ArrayList<Step>();
  if(AgentPedagogy.focus(task.gaps())==AgentPedagogy.Focus.RULE){
   var toll=task.toll();
   if(ArtespFreeFlowTables.sectionReference(toll,task.day()).isPresent())
    seed.add(new Step(Strategy.REGULATOR,ArtespFreeFlowTables.MOGI_SOURCE,0));
   else if(OfficialDutraFreeFlow.metroPortal(toll))
    seed.add(new Step(Strategy.REGULATOR,URI.create(OfficialDutraFreeFlow.SOURCE),0));
   else if(OfficialRioSantosFreeFlow.hasRule(toll))
    seed.add(new Step(Strategy.OPERATOR,URI.create(OfficialRioSantosFreeFlow.RULE_SOURCE),0));
  }
  if(geographic(task)){
   if(task.toll().uf().equals("SP"))
    seed.add(new Step(Strategy.GEOGRAPHIC,URI.create("https://dadosabertos.artesp.sp.gov.br/api/3/action/package_show?id=malha-rodoviaria"),0));
   else if(task.toll().uf().equals("MG"))
    seed.add(new Step(Strategy.GEOGRAPHIC,URI.create(OfficialMinasTollLocations.ANTT),0));
   else if(task.toll().uf().equals("RJ"))
    seed.add(new Step(Strategy.GEOGRAPHIC,URI.create(SourceDiscovery.DIRECTORY),0));
  }
  candidates.stream().filter(TollResearchTraining::regulator).findFirst()
   .ifPresent(u->seed.add(new Step(Strategy.REGULATOR,u,0)));
  for(String raw:task.toll().sourceUrl().split("\\s+\\|\\s+"))try{
   URI u=URI.create(raw.strip());if(allowed(u))seed.add(new Step(Strategy.CATALOG_SOURCE,u,0));
  }catch(RuntimeException ignored){}
  candidates.stream().filter(u->!regulator(u)&&seed.stream().noneMatch(s->s.url().equals(u))).distinct()
   .limit(2).forEach(u->seed.add(new Step(Strategy.OPERATOR,u,0)));
  candidates.stream().filter(TollResearchTraining::regulator).skip(1).findFirst()
   .ifPresent(u->seed.add(new Step(Strategy.REGULATOR,u,0)));
  seed.removeIf(step->!allowed(step.url()));
  if(!seed.isEmpty()){
   var first=seed.remove(0);if(scheduled.add(first.url()))queue.add(first);
  }
  for(var u:prior.stream().limit(2).toList())
   if(allowed(u)&&!cautions.contains(u)&&scheduled.add(u))queue.add(new Step(Strategy.LINKED_DOCUMENTS,u,1));
  // Keep the required first source. Feedback only orders the remaining candidates.
  seed.sort(Comparator.<Step>comparingInt(step->cautions.contains(step.url())?1:0)
   .thenComparing(Comparator.comparingInt((Step step)->ranks.getOrDefault(step.strategy(),0)).reversed()));
  for(var step:seed)if(scheduled.add(step.url()))queue.add(step);
  var leads=new ArrayList<Lead>();var attempts=new ArrayList<Attempt>();boolean failure=false;
  while(!queue.isEmpty()&&attempts.size()<budget){
   Step step=queue.removeFirst();Page page;
   try{
    page=fetcher.fetch(step.url());
    if(page==null||!page.url().equals(step.url())||page.text().isBlank())throw new IOException("Fonte incompatível");
   }catch(IOException|RuntimeException ex){failure=true;attempts.add(new Attempt(step.strategy(),step.url(),"indisponível"));continue;}
   String n=norm(plain(page.text()));
   String road=norm(task.toll().road()),concession=norm(task.toll().concession());
   boolean identity=(!road.isBlank()&&n.contains(road))||(!concession.isBlank()&&n.contains(concession));
   boolean topic=n.matches("(?s).*\\b(tarifa|tarifas|pedagio|pedagios|reajuste|deliberacao|resolucao)\\b.*");
   boolean geoTopic=geographic(task)&&n.matches("(?s).*\\b(malha|georreferenciamento|coordenadas|localizacao|acessos|geografico|geoespacial)\\b.*");
   if(identity&&(topic||geoTopic))leads.add(new Lead(page.url(),"Identidade e tema presentes; conferir escopo e vigência"));
   try{reviewer.inspect(task,page);}catch(IOException|RuntimeException ex){failure=true;}
   attempts.add(new Attempt(step.strategy(),step.url(),identity&&(topic||geoTopic)?"indício":"sem correspondência suficiente"));
   if(step.depth()<2)for(var u:links(task,page))if(scheduled.add(u))queue.addLast(new Step(Strategy.LINKED_DOCUMENTS,u,step.depth()+1));
  }
  Outcome result=!leads.isEmpty()?Outcome.LEADS_FOUND:!queue.isEmpty()?Outcome.LIMIT_REACHED:
   failure?Outcome.SOURCE_UNAVAILABLE:Outcome.NO_MATCH;
  return new Result(result,leads,attempts);
 }
}
