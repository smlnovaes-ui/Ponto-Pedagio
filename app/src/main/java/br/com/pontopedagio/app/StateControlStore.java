package br.com.pontopedagio.app;

import android.content.Context;
import br.com.pontopedagio.core.StateTariffControls;
import java.time.Instant;
import java.util.*;

/** Holds survive restarts and are never cleared by an unavailable source. */
final class StateControlStore {
 private static final Object LOCK=new Object();
 private final android.content.SharedPreferences prefs;
 StateControlStore(Context c){prefs=c.getSharedPreferences("state-tariff-controls-v1",Context.MODE_PRIVATE);}
 List<StateTariffControls.Hold> load(){
  synchronized(LOCK){
   var out=new ArrayList<StateTariffControls.Hold>();
   out.add(StateTariffControls.knownMinasHold(Instant.now()));
   for(var e:prefs.getAll().entrySet())if(e.getKey().startsWith("hold:"))
    out.add(StateTariffControls.decode((String)e.getValue()));
   for(var e:prefs.getAll().entrySet())if(e.getKey().startsWith("release:")){
    var release=StateTariffControls.decodeRelease((String)e.getValue());
    for(int i=0;i<out.size();i++)out.set(i,StateTariffControls.close(out.get(i),release));
   }
   return List.copyOf(out);
  }
 }
 void save(StateTariffControls.Release r){
  synchronized(LOCK){
   String key="release:"+r.uf()+":"+r.concession()+":"+r.act()+":"+r.year();
   String previous=prefs.getString(key,null);
   if(previous==null||StateTariffControls.decodeRelease(previous).effective().isAfter(r.effective()))
    prefs.edit().putString(key,StateTariffControls.encodeRelease(r)).commit();
  }
 }
 void save(StateTariffControls.Hold h){
  synchronized(LOCK){prefs.edit().putString("hold:"+h.uf()+":"+h.concession()+":"+h.act()+":"+h.year(),
   StateTariffControls.encode(h)).commit();}
 }
}
