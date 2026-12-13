package br.com.pontopedagio.core;
import java.io.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
/** Reviewed public alias suggestions. Learning never certifies a passage or tariff. */
public final class SupervisedLearning {
 private final DraftStore store;private static final String ID="00000000-0000-0000-0000-000000000036";
 private final Clock clock;
 public SupervisedLearning(Path root,Clock clock){store=new DraftStore(root);this.clock=clock;}
 public record Rule(String alias,String name,String road,String uf,int km,String concession,Instant reviewedAt,String source){}
 private static String alias(String s){String n=StatementGeography.normalize(s);if(n.length()<4||n.length()>60||!n.matches("[a-z ]+")||n.matches(".*\\b(cpf|telefone|placa|cliente|segurado)\\b.*"))throw new IllegalArgumentException("Informe somente o nome público abreviado da praça");return n;}
 private static boolean same(Rule r,NationalPlazaCatalog.Plaza p){return r.name().equals(p.name())&&r.road().equals(p.road())&&r.uf().equals(p.uf())&&r.km()==p.kmMeters()&&r.concession().equals(p.concession());}
 public synchronized List<Rule> rules()throws IOException{
  if(store.list().isEmpty())return List.of();var out=new ArrayList<Rule>();var data=store.load(ID);
  for(var row:data.lists().values()){if(row.size()!=8)throw new IOException("Regra inválida");out.add(new Rule(row.get(0),row.get(1),row.get(2),row.get(3),Integer.parseInt(row.get(4)),row.get(5),Instant.parse(row.get(6)),row.get(7)));}
  return List.copyOf(out);
 }
 /** Explicit human confirmation plus exact identity in the current public catalog. */
 public synchronized void approve(String publicAlias,NationalPlazaCatalog.Plaza plaza,NationalPlazaCatalog.Catalog catalog,boolean humanApproved)throws IOException{
  if(!humanApproved)throw new IllegalArgumentException("Revisão humana obrigatória");
  saveValidated(publicAlias,plaza,catalog);
 }
 private void saveValidated(String publicAlias,NationalPlazaCatalog.Plaza plaza,NationalPlazaCatalog.Catalog catalog)throws IOException{
  if(!catalog.plazas().contains(plaza)||plaza.status()!=NationalPlazaCatalog.Status.ACTIVE)throw new IllegalArgumentException("Fonte pública obrigatória");
  String name=alias(publicAlias);if(!StatementGeography.phrase(plaza.name(),name))throw new IllegalArgumentException("Alias deve ser trecho do nome público oficial");if(plaza.retrievedAt().isAfter(clock.instant())||Duration.between(plaza.retrievedAt(),clock.instant()).compareTo(Duration.ofDays(1))>0)throw new IllegalArgumentException("Catálogo precisa ser atualizado");
  var existing=new ArrayList<>(rules());for(var r:existing)if(r.alias().equals(name)&&r.road().equals(plaza.road())&&r.uf().equals(plaza.uf())){if(!same(r,plaza))throw new IllegalStateException("Alias conflitante; não promover");return;}
  if(existing.size()>=95)throw new IOException("Limite de regras");existing.add(new Rule(name,plaza.name(),plaza.road(),plaza.uf(),plaza.kmMeters(),plaza.concession(),clock.instant(),plaza.source()));save(existing);
 }
 /** Automatic discovery: only explicit road/UF/km and a unique public name fragment.
  * Never learns from a previous suggestion, private text, or an inferred route. */
 public synchronized boolean observe(Extractor.Transaction tx,NationalPlazaCatalog.Catalog catalog)throws IOException{
  if(tx.kind()!=Extractor.Kind.PASSAGE||tx.debitCents()<0||catalog.rejected()!=0)return false;
  var h=StatementGeography.hints(tx.description());
  if(h.roads().size()!=1||h.states().size()!=1||h.meters().size()!=1)return false;
  var match=StatementGeography.match(tx,catalog);
  if(match.status()!=StatementGeography.Status.CANDIDATE||match.candidates().size()!=1)return false;
  var p=match.candidates().get(0);
  if(p.status()!=NationalPlazaCatalog.Status.ACTIVE||StatementGeography.nameMatches(tx.description(),p))return false;
  String[] words=StatementGeography.normalize(StatementGeography.plazaName(p.name())).split(" ");
  String best="";
  for(int i=0;i<words.length;i++)for(int j=i+1;j<=words.length;j++){
   String candidate=String.join(" ",Arrays.copyOfRange(words,i,j));
   if(candidate.equals(String.join(" ",words))||candidate.length()<=best.length()||!StatementGeography.phrase(tx.description(),candidate))continue;
   try{alias(candidate);}catch(IllegalArgumentException e){continue;}
   if(catalog.plazas().stream().filter(q->q.road().equals(p.road())&&q.uf().equals(p.uf())&&StatementGeography.phrase(q.name(),candidate)).count()==1)best=candidate;
  }
  if(best.isEmpty())return false;
  int before=rules().size();saveValidated(best,p,catalog);return rules().size()>before;
 }
 /** Drop obsolete automatic aliases only against a usable, fresh, complete snapshot. */
 public synchronized int revalidateAutomatic(NationalPlazaCatalog.Catalog catalog)throws IOException{
  if(catalog.plazas().isEmpty()||catalog.rejected()!=0||catalog.retrievedAt().isAfter(clock.instant())||Duration.between(catalog.retrievedAt(),clock.instant()).compareTo(Duration.ofDays(1))>0)return 0;
  var all=new ArrayList<>(rules());int before=all.size();
  // Do not delete merely absent entries: catalogue coverage can change.
  all.removeIf(r->{var matches=catalog.plazas().stream().filter(p->p.road().equals(r.road())&&p.uf().equals(r.uf())&&StatementGeography.phrase(p.name(),r.alias())).collect(java.util.stream.Collectors.toList());
   return matches.size()>1||matches.size()==1&&(!same(r,matches.get(0))||matches.get(0).status()!=NationalPlazaCatalog.Status.ACTIVE||!matches.get(0).source().equals(r.source()));
  });
  if(all.size()!=before)save(all);return before-all.size();
 }
 public synchronized List<NationalPlazaCatalog.Plaza> suggestAutomatic(Extractor.Transaction tx,NationalPlazaCatalog.Catalog catalog)throws IOException{
  if(tx.kind()!=Extractor.Kind.PASSAGE||catalog.rejected()!=0||catalog.retrievedAt().isAfter(clock.instant())||Duration.between(catalog.retrievedAt(),clock.instant()).compareTo(Duration.ofDays(1))>0)return List.of();
  var candidates=suggest(tx,catalog);
  if(candidates.size()!=1)return List.of();
  var p=candidates.get(0);
  String municipality=StatementGeography.explicit(tx.description(),"municipio"),concession=StatementGeography.explicit(tx.description(),"concessionaria");
  if(!municipality.isEmpty()&&!municipality.equals(StatementGeography.normalize(p.municipality()))||!concession.isEmpty()&&!concession.equals(StatementGeography.normalize(p.concession())))return List.of();
  for(var r:rules())if(same(r,p)&&StatementGeography.phrase(tx.description(),r.alias())&&catalog.plazas().stream().filter(q->q.road().equals(p.road())&&q.uf().equals(p.uf())&&StatementGeography.phrase(q.name(),r.alias())).count()==1)return candidates;
  return List.of();
 }
 private void save(List<Rule> rules)throws IOException{var rows=new HashMap<String,List<String>>();int i=0;for(var r:rules)rows.put(Integer.toString(i++),List.of(r.alias(),r.name(),r.road(),r.uf(),Integer.toString(r.km()),r.concession(),r.reviewedAt().toString(),r.source()));store.save(ID,new DraftStore.Snapshot(Map.of("schema","public-alias-v1"),rows));}
 public synchronized void revoke(Rule rule)throws IOException{var list=new ArrayList<>(rules());if(list.remove(rule))save(list);}
 /** Only hints for unresolved descriptions. Road + UF must be explicit and current catalogue must still agree. */
 public List<NationalPlazaCatalog.Plaza> suggest(Extractor.Transaction tx,NationalPlazaCatalog.Catalog catalog)throws IOException{
  var h=StatementGeography.hints(tx.description());if(h.roads().size()!=1||h.states().size()!=1||h.meters().size()>1||tx.kind()==Extractor.Kind.NON_TOLL||tx.debitCents()<0)return List.of();
  var result=new LinkedHashSet<NationalPlazaCatalog.Plaza>();for(var rule:rules()){
   if(!h.roads().contains(rule.road())||!h.states().contains(rule.uf())||!StatementGeography.phrase(tx.description(),rule.alias())||(!h.meters().isEmpty()&&!h.meters().contains(rule.km())))continue;
   for(var p:catalog.plazas())if(same(rule,p)&&p.status()==NationalPlazaCatalog.Status.ACTIVE&&p.source().equals(rule.source()))result.add(p);
  }return List.copyOf(result);
 }
}
