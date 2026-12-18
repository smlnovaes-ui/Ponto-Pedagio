package br.com.pontopedagio.app;

import android.content.Context;
import android.graphics.*;
import br.com.pontopedagio.core.*;
import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.json.*;

/** Reads image annexes from the DOE. Unreviewed OCR results remain research leads. */
final class ArtespImageResearch {
 private static final String PREFS="artesp-image-research-v1";
 private static String key(URI source){return TariffSourceMonitor.digest(source.toString().getBytes(StandardCharsets.UTF_8));}
 private static android.content.SharedPreferences prefs(Context c){return c.getSharedPreferences(PREFS,Context.MODE_PRIVATE);}
 static void inspect(Context c,URI source,byte[] bytes,NationalTollCatalog.Catalog catalog)throws Exception{
  var parsed=ArtespFreeFlowTables.context(source,bytes,Instant.now());String key=key(source);
  if(parsed.isEmpty()){prefs(c).edit().remove(key).commit();return;}
  var doc=parsed.get();
  String catalogSignature=String.join("\n",catalog.tolls().stream().filter(t->t.uf().equals("SP"))
   .map(t->t.id()+"|"+t.road()+"|"+t.kmMeters()+"|"+t.carTariff()+"|"+t.validFrom()+"|"+t.sourceUrl()).sorted().toList());
  String signature=doc.documentHash()+":"+TariffSourceMonitor.digest(catalogSignature.getBytes(StandardCharsets.UTF_8));
  if(signature.equals(prefs(c).getString("hash:"+key,"")))return;
  // Clear old findings before inspecting a changed publication.
  prefs(c).edit().remove(key).remove("hash:"+key).commit();
  var findings=new ArrayList<ArtespFreeFlowTables.Finding>();boolean complete=true;
  for(byte[] image:doc.images()){
   var reviewed=ArtespFreeFlowTables.reviewed(doc,image);
   if(reviewed.isPresent()){findings.add(reviewed.get());continue;}
   try{
    String text=recognize(image);
    ArtespFreeFlowTables.candidate(doc,text).ifPresent(findings::add);
   }catch(Exception e){complete=false;android.util.Log.w("PontoRota","Imagem de tarifa pendente",e);}
  }
  var a=new JSONArray();
  for(var f:findings){
   var j=new JSONObject();j.put("road",f.road());j.put("portal",f.portal());j.put("km",f.km());j.put("name",f.name());
   j.put("scope",f.scope().name());j.put("full",f.full().toPlainString());j.put("from",f.from().toString());
   j.put("through",f.through()==null?"":f.through().toString());j.put("source",f.source().toString());
   j.put("act",f.act());j.put("reviewed",f.reviewed());
   ArtespFreeFlowTables.possibleCatalogPrice(doc,f,catalog).ifPresent(price->{
    if(price.compareTo(f.full())!=0)try{j.put("possibleConflict",price.toPlainString());}catch(JSONException ignored){}
   });a.put(j);
  }
  var edit=prefs(c).edit().putString(key,a.toString());
  if(complete)edit.putString("hash:"+key,signature);
  edit.commit();
 }
 private record Line(String text,Rect box){}
 private static String recognize(byte[] bytes)throws Exception{
  var options=new BitmapFactory.Options();options.inJustDecodeBounds=true;
  BitmapFactory.decodeByteArray(bytes,0,bytes.length,options);
  if(options.outWidth<40||options.outHeight<30||options.outWidth>2400||options.outHeight>2400)throw new IOException("Imagem fora do limite");
  Bitmap original=BitmapFactory.decodeByteArray(bytes,0,bytes.length);
  if(original==null)throw new IOException("Imagem inválida");
  int scale=Math.max(1,Math.min(3,1800/Math.max(original.getWidth(),original.getHeight())));
  Bitmap white=Bitmap.createBitmap(original.getWidth()*scale,original.getHeight()*scale,Bitmap.Config.ARGB_8888);
  try{
   Canvas canvas=new Canvas(white);canvas.drawColor(Color.WHITE);
   canvas.drawBitmap(original,null,new Rect(0,0,white.getWidth(),white.getHeight()),new Paint(Paint.FILTER_BITMAP_FLAG));
   try(var recognizer=TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)){
    var result=Tasks.await(recognizer.process(InputImage.fromBitmap(white,0)),20,TimeUnit.SECONDS);
    var lines=new ArrayList<Line>();
    for(var block:result.getTextBlocks())for(var line:block.getLines()){
     Rect box=line.getBoundingBox();if(box!=null&&!box.isEmpty())lines.add(new Line(line.getText(),box));
    }
    lines.sort(Comparator.<Line>comparingInt(l->l.box().centerY()).thenComparingInt(l->l.box().left));
    var rows=new ArrayList<List<Line>>();
    for(var line:lines){
     if(rows.isEmpty()){rows.add(new ArrayList<>(List.of(line)));continue;}
     var last=rows.get(rows.size()-1);Rect first=last.get(0).box();
     if(Math.abs(first.centerY()-line.box().centerY())<=Math.max(2,Math.min(first.height(),line.box().height())/2))last.add(line);
     else rows.add(new ArrayList<>(List.of(line)));
    }
    var text=new StringBuilder();
    for(var row:rows){row.sort(Comparator.comparingInt(l->l.box().left));
     text.append(String.join(" ",row.stream().map(Line::text).toList())).append('\n');}
    return text.toString();
   }
  }finally{white.recycle();original.recycle();}
 }
 static List<TollResearchWorker.Finding> details(Context c){
  var out=new ArrayList<TollResearchWorker.Finding>();
  for(var entry:new TreeMap<>(prefs(c).getAll()).entrySet()){
   if(entry.getKey().startsWith("hash:"))continue;
   try{
    var a=new JSONArray((String)entry.getValue());
    for(int i=0;i<a.length();i++){
     var j=a.getJSONObject(i);String title=j.getString("road")+" · "+j.getString("portal")+" · "+j.getString("name");
     String detail=(j.getBoolean("reviewed")?"Tabela oficial revisada":"Indício OCR, requer revisão")+
      "\nEscopo: "+j.getString("scope")+" · km "+j.getInt("km")/1000.0+
      "\nTarifa integral: R$ "+j.getString("full")+"\nVigência: "+j.getString("from")+" a "+j.optString("through","")+
      "\nDeliberação "+j.getInt("act")+" · "+j.getString("source")+
      "\nA passagem e os acessos ainda exigem confirmação.";
     out.add(new TollResearchWorker.Finding(title,detail));
    }
   }catch(Exception ignored){}
  }
  return List.copyOf(out);
 }
}
