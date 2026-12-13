package br.com.pontopedagio.core;
import java.util.*;
import java.nio.file.Path;
import java.io.IOException;
import static br.com.pontopedagio.core.Collaboration.Specialist;
/** Device-local operational knowledge, not facts about trips. Only independently checked outcomes change rank. */
public final class SpecialistKnowledge {
 private static final String ID="00000000-0000-0000-0000-000000000050";
 private static final Object LOCK=new Object();
 private final DraftStore store;
 public SpecialistKnowledge(Path root){store=new DraftStore(root);}
 public enum Capability {
  COORDINATION(Specialist.NEXUS,Specialist.ARGOS), QUESTION(Specialist.ATLAS,Specialist.NEXUS),
  EXTRACT_LABELS(Specialist.EXTRATOR,Specialist.ARGOS), EXTRACT_LAYOUT(Specialist.EXTRATOR,Specialist.ARGOS),
  ROUTE_GEOMETRY(Specialist.CARTOGRAFO,Specialist.ARGOS), ROUTE_SEQUENCE(Specialist.CARTOGRAFO,Specialist.ARGOS),
  SOURCE_DISCOVERY(Specialist.PESQUISADOR,Specialist.ARGOS), TARIFF_VALIDATION(Specialist.PESQUISADOR,Specialist.ARGOS),
  TOTAL(Specialist.PASCAL,Specialist.ARGOS), AUDIT(Specialist.ARGOS,Specialist.NEXUS), DOCUMENT(Specialist.EDITOR,Specialist.ARGOS), EXTRACT_TRACE(Specialist.EXTRATOR,Specialist.ARGOS), GEO_CONSISTENCY(Specialist.CARTOGRAFO,Specialist.ARGOS), DOCUMENT_FIDELITY(Specialist.EDITOR,Specialist.ARGOS);
  public final Specialist owner,reviewer;Capability(Specialist owner,Specialist reviewer){this.owner=owner;this.reviewer=reviewer;}
 }
 public enum Strategy { PRIMARY, FALLBACK }
 public enum Verdict { VERIFIED, REJECTED, PENDING }
 public record Observation(UUID id,Capability capability,Strategy strategy,Specialist producer,Specialist reviewer,Verdict verdict){
  public Observation{Objects.requireNonNull(id);Objects.requireNonNull(capability);Objects.requireNonNull(strategy);Objects.requireNonNull(producer);Objects.requireNonNull(reviewer);Objects.requireNonNull(verdict);}
 }
 public record Score(int verified,int rejected,int pending,int consecutiveFailures){
  public boolean suspended(){return consecutiveFailures>=2;}
  public int rank(){return verified-rejected*2;}
 }
 public record Profile(Specialist specialist,List<Capability> capabilities,Map<Capability,Map<Strategy,Score>> scores){public Profile{capabilities=List.copyOf(capabilities);scores=Map.copyOf(scores);}}
 private static String key(Capability c,Strategy s){return c.name()+":"+s.name();}
 private Map<String,List<String>> read()throws IOException{
  if(store.list().isEmpty())return new HashMap<>();
  var snap=store.load(ID);if(!"specialist-v1".equals(snap.values().get("schema")))throw new IOException("Memória incompatível");
  return new HashMap<>(snap.lists());
 }
 private static Score readScore(Map<String,List<String>> data,Capability c,Strategy s){
  var row=data.get(key(c,s));if(row==null)return new Score(0,0,0,0);
  if(row.size()!=4)throw new IllegalArgumentException("Memória inválida");
  int[] v=row.stream().mapToInt(Integer::parseInt).toArray();for(int x:v)if(x<0||x>10000)throw new IllegalArgumentException("Memória inválida");
  return new Score(v[0],v[1],v[2],v[3]);
 }
 public boolean learn(Observation o)throws IOException{
  if(o.producer()!=o.capability().owner||o.reviewer()!=o.capability().reviewer||o.producer()==o.reviewer())return false;
  synchronized(LOCK){
   var data=read();var events=new ArrayList<>(data.getOrDefault("events",List.of()));
   if(events.contains(o.id().toString()))return false;
   // Bounded replay window; identifiers are random event IDs, not trip IDs.
   var before=readScore(data,o.capability(),o.strategy());int v=before.verified(),r=before.rejected(),p=before.pending(),f=before.consecutiveFailures();
   if(v+r+p>=1000){v/=2;r/=2;p/=2;}
   switch(o.verdict()){case VERIFIED->{v++;f=0;}case REJECTED->{r++;f=Math.min(10000,f+1);}case PENDING->p++;}
   data.put(key(o.capability(),o.strategy()),List.of(""+v,""+r,""+p,""+f));
   events.add(o.id().toString());if(events.size()>2000)events.remove(0);data.put("events",events);
   store.save(ID,new DraftStore.Snapshot(Map.of("schema","specialist-v1"),data));return true;
  }
 }
 public Score score(Capability c,Strategy s)throws IOException{synchronized(LOCK){return readScore(read(),c,s);}}
 public Profile profile(Specialist specialist)throws IOException{
  synchronized(LOCK){var data=read();var capabilities=new ArrayList<Capability>();var scores=new EnumMap<Capability,Map<Strategy,Score>>(Capability.class);
   for(var c:Capability.values())if(c.owner==specialist){capabilities.add(c);var m=new EnumMap<Strategy,Score>(Strategy.class);for(var s:Strategy.values())m.put(s,readScore(data,c,s));scores.put(c,Map.copyOf(m));}
   return new Profile(specialist,capabilities,scores);
  }
 }
 /** Advisory only; never skips a required check. Suspended strategies require an independent retest. */
 public List<Strategy> prioritize(Capability c)throws IOException{
  synchronized(LOCK){var data=read();var list=new ArrayList<>(List.of(Strategy.values()));list.removeIf(s->readScore(data,c,s).suspended());list.sort(Comparator.comparingInt((Strategy s)->readScore(data,c,s).rank()).reversed());return List.copyOf(list);}
 }
}
