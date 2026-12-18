package br.com.pontopedagio.app;
import android.content.Context;
import br.com.pontopedagio.core.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;

/** Stores references separately from route charges. */
final class StateFreeFlowResearch {
 private static final String NAME="state-free-flow-references-v1";
 static void save(Context c,URI source,List<StateFreeFlowTables.Reference> refs)throws JSONException{
  var p=c.getSharedPreferences(NAME,Context.MODE_PRIVATE);
  String key=TariffSourceMonitor.digest(source.toString().getBytes(StandardCharsets.UTF_8));
  var a=new JSONArray();
  for(var ref:refs){var s=ref.scope();var j=new JSONObject();j.put("title",s.road()+" · "+ref.portal()+" · "+s.km()/1000.0);
   j.put("detail","Concessão: "+s.concession()+"\nSentido: "+s.direction()+"\nRegra: "+s.rule()+
    "\nEntrada: "+s.entry()+" · saída: "+s.exit()+"\nTarifa integral: R$ "+ref.full().toPlainString()+
    "\nDesde "+ref.from()+" · ato "+ref.act()+"\n"+source+"\nA passagem exige comprovação na rota.");
   a.put(j);
  }
  if(a.length()==0)p.edit().remove(key).apply();else p.edit().putString(key,a.toString()).apply();
 }
 static List<TollResearchWorker.Finding> details(Context c){
  var out=new ArrayList<TollResearchWorker.Finding>();
  for(var v:c.getSharedPreferences(NAME,Context.MODE_PRIVATE).getAll().values())try{
   var a=new JSONArray((String)v);for(int i=0;i<a.length();i++){var j=a.getJSONObject(i);
    out.add(new TollResearchWorker.Finding(j.getString("title"),j.getString("detail")));}
  }catch(Exception ignored){}
  return out;
 }
}
