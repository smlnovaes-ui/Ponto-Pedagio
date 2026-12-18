package br.com.pontopedagio.app;

import android.content.Context;
import android.content.SharedPreferences;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.UUID;

/** Durable progress shared by the monthly and manual checks. */
final class TariffCheckRuns {
 private static final Object LOCK=new Object();
 static final String FED="FED",SP="SP",RJ="RJ",MG="MG",PR="PR";
 static final String[] BRANCHES={FED,SP,RJ,MG,PR};
 private static final int ALL=31;
 private TariffCheckRuns(){}
 private static SharedPreferences prefs(Context c){return c.getSharedPreferences("tariff-check-runs-v1",Context.MODE_PRIVATE);}
 static String begin(Context c,String trigger){
  synchronized(LOCK){
   var p=prefs(c);String id=p.getString("active","");
   if(!id.isEmpty())return id;
   id=UUID.randomUUID().toString();
   p.edit().putString("active",id).putInt("done",0).putInt("pending",0)
    .putString("started",Instant.now().toString()).putString("trigger",trigger).commit();
   return id;
  }
 }
 private static int bit(String branch){
  for(int i=0;i<BRANCHES.length;i++)if(BRANCHES[i].equals(branch))return 1<<i;
  throw new IllegalArgumentException("Etapa inválida");
 }
 static void finish(Context c,String id,String branch,boolean pending){
  if(id==null)return; // Work scheduled by an earlier app version.
  synchronized(LOCK){
   var p=prefs(c);if(!id.equals(p.getString("active","")))return;
   int done=p.getInt("done",0)|bit(branch);
   int warnings=p.getInt("pending",0)|(pending?bit(branch):0);
   var e=p.edit().putInt("done",done).putInt("pending",warnings);
   if(done==ALL){
    e.remove("active").putString("lastFinished",Instant.now().toString())
     .putInt("lastPending",warnings).putString("lastStarted",p.getString("started",""))
     .putString("lastTrigger",p.getString("trigger",""));
   }
   e.commit();
  }
 }
 static String status(Context c){
  synchronized(LOCK){
   var p=prefs(c);String active=p.getString("active","");
   if(!active.isEmpty())return "Conferência em andamento. Etapas concluídas "+Integer.bitCount(p.getInt("done",0))+"/5.";
   String last=p.getString("lastFinished","");
   if(last.isEmpty())return "Nenhuma conferência concluída nesta versão.";
   int pending=p.getInt("lastPending",0);var names=new StringBuilder();
   for(String b:BRANCHES)if((pending&bit(b))!=0){if(names.length()>0)names.append(", ");names.append(b.equals(FED)?"federal":b);}
   String display=DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm",Locale.forLanguageTag("pt-BR"))
    .withZone(ZoneId.of("America/Sao_Paulo")).format(Instant.parse(last));
   return "Última conferência encerrada em "+display+".\n"+
    (pending==0?"Etapas concluídas sem pendências sinalizadas.":"Etapas com pendências ou falhas "+names+".");
  }
 }
}
