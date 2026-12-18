package br.com.pontopedagio.core;

import java.io.IOException;
import java.nio.file.Path;
import java.util.*;

/** Local feedback for search order. Only accepted revisions improve a strategy's rank. */
public final class ResearchPracticeMemory {
 private static final String ID="00000000-0000-0000-0000-000000000085";
 private static final Object LOCK=new Object();
 private final DraftStore store;
 public ResearchPracticeMemory(Path root){store=new DraftStore(root);}
 private Map<String,List<String>> read()throws IOException{
  if(store.list().isEmpty())return new HashMap<>();
  var s=store.load(ID);if(!"research-practice-v1".equals(s.values().get("schema")))throw new IOException("Memória incompatível");
  return new HashMap<>(s.lists());
 }
 private static String key(AgentPedagogy.Focus f,TollResearchTraining.Strategy s){return f.name()+":"+s.name();}
 public Map<TollResearchTraining.Strategy,Integer> ranks(AgentPedagogy.Focus focus)throws IOException{
  synchronized(LOCK){
   var rows=read();var ranks=new EnumMap<TollResearchTraining.Strategy,Integer>(TollResearchTraining.Strategy.class);
   for(var strategy:TollResearchTraining.Strategy.values()){
    var row=rows.get(key(focus,strategy));
    if(row!=null&&row.size()==1)try{ranks.put(strategy,Math.max(0,Math.min(1000,Integer.parseInt(row.get(0)))));}
     catch(NumberFormatException e){throw new IOException("Pontuação inválida",e);}
   }return Map.copyOf(ranks);
  }
 }
 /** acceptedSources must come from the existing revision validator after publication to the local store. */
 public void observe(UUID event,AgentPedagogy.Focus focus,TollResearchTraining.Result result,Set<java.net.URI> acceptedSources)throws IOException{
  synchronized(LOCK){
   var rows=read();var events=new ArrayList<>(rows.getOrDefault("events",List.of()));
   if(events.contains(event.toString()))return;
   var strategies=EnumSet.noneOf(TollResearchTraining.Strategy.class);
   for(var attempt:result.attempts())if(acceptedSources.contains(attempt.url())&&attempt.result().equals("indício"))
    strategies.add(attempt.strategy());
   if(strategies.isEmpty())return;
   var ranks=ranks(focus);
   for(var strategy:strategies)rows.put(key(focus,strategy),List.of(""+Math.min(1000,ranks.getOrDefault(strategy,0)+1)));
   events.add(event.toString());if(events.size()>2000)events.remove(0);rows.put("events",events);
   store.save(ID,new DraftStore.Snapshot(Map.of("schema","research-practice-v1"),rows));
  }
 }
}
