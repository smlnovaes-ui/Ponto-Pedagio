package br.com.pontopedagio.core;
import java.util.*;
import static br.com.pontopedagio.core.Collaboration.*;
/** In-session direct, typed requests; no free-text commands or cross-appointment access. */
public final class SpecialistExchange {
 public enum Topic { DOCUMENT, GEOGRAPHY, TARIFF, CALCULATION, AUDIT, PRESENTATION }
 public enum State { ANSWERED, PENDING, CONFLICT }
 public record Query(Context context,UUID id,Specialist from,Specialist to,Topic topic){}
 public record Reply(Query query,Specialist producer,State state){}
 private final Context context;private boolean closed;
 private final Map<UUID,Query> active=new HashMap<>();
 private final Map<UUID,Reply> replies=new HashMap<>();
 public SpecialistExchange(Context context){this.context=Objects.requireNonNull(context);}
 private static Specialist owner(Topic t){return switch(t){case DOCUMENT->Specialist.EXTRATOR;case GEOGRAPHY->Specialist.CARTOGRAFO;case TARIFF->Specialist.PESQUISADOR;case CALCULATION->Specialist.PASCAL;case AUDIT->Specialist.ARGOS;case PRESENTATION->Specialist.EDITOR;};}
 public synchronized Query ask(Specialist from,Topic topic){
  Objects.requireNonNull(from);Objects.requireNonNull(topic);var to=owner(topic);
  if(closed||from==to||active.size()+replies.size()>=100)throw new IllegalStateException("Consulta indisponível");
  var q=new Query(context,UUID.randomUUID(),from,to,topic);active.put(q.id(),q);return q;
 }
 public synchronized boolean reply(Reply r){
  if(closed||r==null||r.query()==null||r.state()==null||!context.equals(r.query().context())||!r.query().equals(active.get(r.query().id()))||r.producer()!=r.query().to())return false;
  active.remove(r.query().id());replies.put(r.query().id(),r);return true;
 }
 synchronized void close(){closed=true;active.clear();replies.clear();}
 public synchronized Optional<Reply> read(Query query,Specialist requester){if(closed||query==null||requester!=query.from()||!context.equals(query.context()))return Optional.empty();var r=replies.get(query.id());return r!=null&&query.equals(r.query())?Optional.of(r):Optional.empty();}
}
