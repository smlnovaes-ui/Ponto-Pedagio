package br.com.pontopedagio.core;

import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.*;
import java.util.*;

/** Public, bounded research episodes. No trip, driver, document text or model transcript is stored. */
public final class InvestigationMemory {
 private static final String ID="00000000-0000-0000-0000-000000000085";
 private static final Object LOCK=new Object();
 private static final int LIMIT=500;
 private final DraftStore store;
 private final Clock clock;
 public InvestigationMemory(Path root,Clock clock){store=new DraftStore(root);this.clock=Objects.requireNonNull(clock);}
 public enum Verdict { ACCEPTED, CONFLICT, REVIEW_REQUESTED, UNAVAILABLE, NO_MATCH, PENDING }
 public record Context(String road,String uf,int km,TollSemantics.Kind kind,String concessionHash,AgentPedagogy.Focus focus){
  public Context{
   if(road==null||!road.matches("(BR|SP|RJ|MG)-[0-9]{3}")||!CoveragePriority.primary(uf)||km<0||
      kind==null||concessionHash==null||!concessionHash.matches("[a-f0-9]{64}")||focus==null)
    throw new IllegalArgumentException("Contexto público inválido");
  }
 }
 public record Step(TollResearchTraining.Strategy strategy,String source,String result,boolean accepted){
  public Step{
   Objects.requireNonNull(strategy);
   if(source==null||!source.isEmpty()&&!safe(URI.create(source))||
      !Set.of("indício","indisponível","sem correspondência suficiente").contains(result))
    throw new IllegalArgumentException("Etapa inválida");
   if(accepted&&(!result.equals("indício")||source.isEmpty()))throw new IllegalArgumentException("Aceitação inválida");
  }
 }
 public enum Reason {
  NONE, WRONG_DIRECTION, WRONG_SCOPE, STALE_DATE, DUPLICATE, SOURCE_CONFLICT, OTHER;
  public AgentPedagogy.Action recommended(){return switch(this){
   case WRONG_DIRECTION->AgentPedagogy.Action.LOCATE;
   case DUPLICATE->AgentPedagogy.Action.AUDIT;
   case STALE_DATE->AgentPedagogy.Action.RESEARCH;
   default->AgentPedagogy.Action.HOLD;
  };}
 }
 public record Episode(UUID id,Instant at,Context context,Verdict verdict,List<Step> steps,Reason reason,Verdict previousVerdict){
  public Episode(UUID id,Instant at,Context context,Verdict verdict,List<Step> steps){this(id,at,context,verdict,steps,Reason.NONE,verdict);}
  public Episode{
   Objects.requireNonNull(id);Objects.requireNonNull(at);Objects.requireNonNull(context);Objects.requireNonNull(verdict);Objects.requireNonNull(reason);Objects.requireNonNull(previousVerdict);
   steps=List.copyOf(steps);if(steps.size()>12)throw new IllegalArgumentException("Traço extenso");
   if(verdict==Verdict.ACCEPTED&&steps.stream().noneMatch(Step::accepted))throw new IllegalArgumentException("Sem fonte aceita");
   if(verdict!=Verdict.ACCEPTED&&steps.stream().anyMatch(Step::accepted))throw new IllegalArgumentException("Aceitação inconsistente");
  }
 }
 private static boolean safe(URI u){
  return u!=null&&u.getRawQuery()==null&&u.getFragment()==null&&u.getUserInfo()==null&&u.getPort()==-1&&TollResearchTraining.allowed(u);
 }
 private static String hash(String s){return TariffSourceMonitor.digest(s.getBytes(StandardCharsets.UTF_8));}
 public static Context context(TollResearchTraining.Task t){
  var p=t.toll();return new Context(p.road(),p.uf(),p.kmMeters(),TollSemantics.kind(p),hash(p.concession()),AgentPedagogy.focus(t.gaps()));
 }
 /** acceptedSources must originate in the validated revision store. */
 public Episode capture(UUID id,TollResearchTraining.Task task,TollResearchTraining.Result result,
                        Verdict verdict,Set<URI> acceptedSources){
  var steps=new ArrayList<Step>();
  for(var a:result.attempts()){
   String url=safe(a.url())?a.url().toString():"";
   steps.add(new Step(a.strategy(),url,a.result(),verdict==Verdict.ACCEPTED&&!url.isEmpty()&&acceptedSources.contains(a.url())&&a.result().equals("indício")));
  }
  // A source with a query can be valid, but it cannot be reused safely.
  if(verdict==Verdict.ACCEPTED&&steps.stream().noneMatch(Step::accepted))verdict=Verdict.PENDING;
  return new Episode(id,clock.instant(),context(task),verdict,steps);
 }
 private static Duration ttl(Verdict v){return switch(v){
  case ACCEPTED->Duration.ofDays(180);case CONFLICT,REVIEW_REQUESTED->Duration.ofDays(30);
  case UNAVAILABLE->Duration.ofHours(6);case NO_MATCH,PENDING->Duration.ofDays(7);
 };}
 private boolean fresh(Episode e){Instant now=clock.instant();return !e.at().isAfter(now)&&now.isBefore(e.at().plus(ttl(e.verdict())));}
 private static String encode(Episode e)throws IOException{
  var bytes=new ByteArrayOutputStream();try(var out=new DataOutputStream(bytes)){
   out.writeInt(3);out.writeUTF(e.id().toString());out.writeLong(e.at().toEpochMilli());
   var c=e.context();out.writeUTF(c.road());out.writeUTF(c.uf());out.writeInt(c.km());out.writeUTF(c.kind().name());
   out.writeUTF(c.concessionHash());out.writeUTF(c.focus().name());out.writeUTF(e.verdict().name());out.writeUTF(e.reason().name());out.writeUTF(e.previousVerdict().name());out.writeInt(e.steps().size());
   for(var s:e.steps()){out.writeUTF(s.strategy().name());out.writeUTF(s.source());out.writeUTF(s.result());out.writeBoolean(s.accepted());}
  }return Base64.getEncoder().encodeToString(bytes.toByteArray());
 }
 private static Episode decode(String value)throws IOException{
  if(value.length()>40000)throw new IOException("Traço extenso");
  try(var in=new DataInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(value)))){
   int version=in.readInt();if(version<1||version>3)throw new IOException("Versão inválida");
   UUID id=UUID.fromString(in.readUTF());Instant at=Instant.ofEpochMilli(in.readLong());
   var c=new Context(in.readUTF(),in.readUTF(),in.readInt(),TollSemantics.Kind.valueOf(in.readUTF()),in.readUTF(),AgentPedagogy.Focus.valueOf(in.readUTF()));
   var v=Verdict.valueOf(in.readUTF());var reason=version>=2?Reason.valueOf(in.readUTF()):Reason.NONE;
   var previous=version>=3?Verdict.valueOf(in.readUTF()):v;int n=in.readInt();if(n<0||n>12)throw new IOException("Etapas inválidas");
   var steps=new ArrayList<Step>();for(int i=0;i<n;i++)steps.add(new Step(TollResearchTraining.Strategy.valueOf(in.readUTF()),in.readUTF(),in.readUTF(),in.readBoolean()));
   if(in.available()!=0)throw new IOException("Dados excedentes");return new Episode(id,at,c,v,steps,reason,previous);
  }catch(RuntimeException e){throw new IOException("Traço inválido",e);}
 }
 private List<Episode> read()throws IOException{
  if(store.list().isEmpty())return new ArrayList<>();
  var s=store.load(ID);if(!"investigation-v1".equals(s.values().get("schema")))throw new IOException("Memória incompatível");
  var out=new ArrayList<Episode>();for(String v:s.lists().getOrDefault("episodes",List.of()))out.add(decode(v));return out;
 }
 public void remember(Episode e)throws IOException{rememberAll(List.of(e));}
 public void rememberAll(Collection<Episode> episodes)throws IOException{
  synchronized(LOCK){
   var rows=read();var ids=new HashSet<UUID>();for(var e:rows)ids.add(e.id());
   boolean changed=false;for(var e:episodes)if(ids.add(e.id())){rows.add(e);changed=true;}
   if(!changed)return;
   rows.removeIf(x->!fresh(x));rows.sort(Comparator.comparing(Episode::at).reversed());
   var encoded=new ArrayList<String>();int size=0;
   for(var row:rows){
    String value=encode(row);if(encoded.size()>=LIMIT||size+value.length()>6_000_000)break;
    encoded.add(value);size+=value.length();
   }
   store.save(ID,new DraftStore.Snapshot(Map.of("schema","investigation-v1"),Map.of("episodes",encoded)));
  }
 }
 public List<Episode> recent()throws IOException{
  synchronized(LOCK){return read().stream().filter(this::fresh).sorted(Comparator.comparing(Episode::at).reversed()).toList();}
 }
 private static int similarity(Context a,Context b){
  if(a.focus()!=b.focus()||a.kind()!=b.kind()||!a.uf().equals(b.uf()))return 0;
  boolean road=a.road().equals(b.road()),operator=a.concessionHash().equals(b.concessionHash());
  if(!road&&!operator)return 0;
  return (road?4:0)+(operator?2:0)+(road&&Math.abs((long)a.km()-b.km())<1000?3:0);
 }
 /** Priorities are leads only. A fresh fetch and the existing validator are always required. */
 public List<URI> suggest(TollResearchTraining.Task task){
  synchronized(LOCK){try{
   Context c=context(task);var scores=new LinkedHashMap<URI,Integer>();
   for(var e:recent())if(e.verdict()==Verdict.ACCEPTED){
    int score=similarity(c,e.context());if(score==0)continue;
    for(var step:e.steps())if(step.accepted()&&!step.source().isEmpty())
     scores.merge(URI.create(step.source()),score,Math::max);
   }
   cautions(task).forEach(scores::remove);
   return scores.keySet().stream().sorted(Comparator.<URI>comparingInt(scores::get).reversed().thenComparing(URI::toString)).limit(2).toList();
  }catch(IOException|RuntimeException e){return List.of();}}
 }
 /** Recent conflicts reduce priority for similar tasks. Sources remain eligible for fresh checks. */
 public Set<URI> cautions(TollResearchTraining.Task task){
  synchronized(LOCK){try{
   Context c=context(task);var urls=new HashSet<URI>();
   for(var e:recent())if((e.verdict()==Verdict.CONFLICT||e.verdict()==Verdict.REVIEW_REQUESTED)&&
     similarity(c,e.context())>0)for(var step:e.steps())if(!step.source().isEmpty()&&step.result().equals("indício"))
      urls.add(URI.create(step.source()));
   return Set.copyOf(urls);
  }catch(IOException|RuntimeException e){return Set.of();}}
 }
 /** A user can request re-review. This never changes the tariff catalog. */
 public boolean requestReview(UUID id)throws IOException{return requestReview(id,Reason.OTHER);}
 public boolean requestReview(UUID id,Reason reason)throws IOException{
  if(reason==null||reason==Reason.NONE)throw new IllegalArgumentException("Motivo obrigatório");
  synchronized(LOCK){
   var rows=read();boolean found=false;
   for(int i=0;i<rows.size();i++){
    var e=rows.get(i);if(!e.id().equals(id))continue;
    var steps=e.steps().stream().map(x->new Step(x.strategy(),x.source(),x.result(),false)).toList();
    rows.set(i,new Episode(e.id(),clock.instant(),e.context(),Verdict.REVIEW_REQUESTED,steps,reason,e.verdict()==Verdict.REVIEW_REQUESTED?e.previousVerdict():e.verdict()));found=true;break;
   }
   if(found){var encoded=new ArrayList<String>();for(var row:rows)encoded.add(encode(row));
    store.save(ID,new DraftStore.Snapshot(Map.of("schema","investigation-v1"),Map.of("episodes",encoded)));}
   return found;
  }
 }
 public void clear()throws IOException{
  synchronized(LOCK){store.save(ID,new DraftStore.Snapshot(Map.of("schema","investigation-v1"),Map.of("episodes",List.of())));}
 }
}
