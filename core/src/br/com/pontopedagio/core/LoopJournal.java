package br.com.pontopedagio.core;
import java.io.*;import java.nio.file.*;import java.util.*;
/** Durable attempt checkpoints, deliberately free of customer data and approval tokens. */
public final class LoopJournal{
 private static final String SLOT="00000000-0000-0000-0000-000000000062";
 private static final Object LOCK=new Object();
 private final DraftStore store;
 public LoopJournal(Path root){store=new DraftStore(root);}
 public enum Owner{NEXUS,CARTOGRAFO,PESQUISADOR,ARGOS}
 public record Entry(UUID run,Owner owner,String stage,List<PontoLoop.Attempt> attempts){public Entry{attempts=List.copyOf(attempts);}}
 public void save(UUID run,Owner owner,String stage,List<PontoLoop.Attempt> attempts)throws IOException{
  if(!stage.equals("RUNNING"))PontoLoop.State.valueOf(stage);
  if(attempts.size()>8)throw new IllegalArgumentException("Tentativas excessivas");
  var encoded=new ArrayList<String>();for(var a:attempts){if(!a.strategy().matches("[\\p{L}0-9 _-]{1,64}"))throw new IllegalArgumentException("Identificador inválido");encoded.add(a.strategy()+"|"+a.check().name());}
  synchronized(LOCK){var data=store.list().isEmpty()?new HashMap<String,List<String>>():new HashMap<>(store.load(SLOT).lists());
   var order=new ArrayList<>(data.getOrDefault("order",List.of()));String key=run.toString();order.remove(key);order.add(key);
   var row=new ArrayList<String>();row.add(owner.name());row.add(stage);row.addAll(encoded);data.put(key,row);
   while(order.size()>48)data.remove(order.remove(0));data.put("order",order);
   store.save(SLOT,new DraftStore.Snapshot(Map.of("schema","loop-v1"),data));
  }
 }
 public List<Entry> entries()throws IOException{
  synchronized(LOCK){if(store.list().isEmpty())return List.of();var snap=store.load(SLOT);if(!"loop-v1".equals(snap.values().get("schema")))throw new IOException("Versão de trilha inválida");
   var out=new ArrayList<Entry>();for(String key:snap.lists().getOrDefault("order",List.of())){var row=snap.lists().get(key);if(row==null||row.size()<2||row.size()>10)throw new IOException("Trilha inválida");var attempts=new ArrayList<PontoLoop.Attempt>();
    for(int i=2;i<row.size();i++){String[] fields=row.get(i).split("\\|",-1);if(fields.length!=2)throw new IOException("Tentativa inválida");attempts.add(new PontoLoop.Attempt(fields[0],PontoLoop.Check.valueOf(fields[1])));}
    out.add(new Entry(UUID.fromString(key),Owner.valueOf(row.get(0)),row.get(1),attempts));
   }return List.copyOf(out);
  }
 }
}
