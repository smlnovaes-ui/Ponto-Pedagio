package br.com.pontopedagio.app;

import android.app.*;
import android.content.*;
import android.os.SystemClock;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.function.BooleanSupplier;

import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class PilotRadarTest {
 @Test public void notificationFilterAndSilence() throws Exception {
  var ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
  var nm=ctx.getSystemService(NotificationManager.class);
  assertTrue(BuildConfig.RADAR_EMULATOR_TEST);
  var listener=new ComponentName(ctx,WhatsAppRadarService.class);
  assertTrue(nm.isNotificationListenerAccessGranted(listener));
  var prefs=ctx.getSharedPreferences(WhatsAppRadarService.PREFS,Context.MODE_PRIVATE);
  prefs.edit().putString(WhatsAppRadarService.GROUP,"GRUPO QA")
   .putBoolean(WhatsAppRadarService.ENABLED,true)
   .putBoolean(WhatsAppRadarService.EXTERNAL,true)
   .remove(WhatsAppRadarService.LOGS).commit();
  try {
   // Instrumentation can stop the app at startup. Re-enable and bind from inside the running test.
   var ui=InstrumentationRegistry.getInstrumentation().getUiAutomation();
   String component=listener.flattenToString();
   shell(ui,"cmd notification disallow_listener "+component);
   shell(ui,"cmd notification allow_listener "+component);
   android.service.notification.NotificationListenerService.requestRebind(listener);
   await(WhatsAppRadarService::listenerConnectedForQa,"Android não conectou o serviço de notificações");
   nm.createNotificationChannel(new NotificationChannel("qa-input","Chamado QA",NotificationManager.IMPORTANCE_LOW));
   int deliveries=WhatsAppRadarService.notificationDeliveriesForQa();
   send(ctx,nm,101,"Outro grupo","https://maps.google.com/?q=-23.1900,-45.8881");
   await(()->WhatsAppRadarService.notificationDeliveriesForQa()>deliveries,"Android não entregou a notificação fora do grupo");
   SystemClock.sleep(350);assertEquals("",prefs.getString(WhatsAppRadarService.LOGS,""));
   send(ctx,nm,102,"grupo qa","http://maps.google.com/?q=-23.1857,-45.8872");
   await(()->prefs.getString(WhatsAppRadarService.LOGS,"").contains("100,3 km"),"Radar não avaliou o chamado recebido pelo Android");
   var alert=java.util.Arrays.stream(nm.getActiveNotifications()).filter(n->n.getId()==6902).findFirst().orElseThrow();
   assertEquals(3,alert.getNotification().actions.length);
   assertEquals("PARAR SOM",alert.getNotification().actions[1].title.toString());
   assertTrue("Toque não iniciado",prefs.getString(WhatsAppRadarService.LOGS,"").contains("[TOCOU]"));
   assertTrue(WhatsAppRadarService.sirenActiveForQa());
   alert.getNotification().actions[1].actionIntent.send();
   await(()->!WhatsAppRadarService.sirenActiveForQa(),"A ação PARAR SOM não silenciou o radar");
   // A repeat within 30 s must not create another alarm/log entry.
   String before=prefs.getString(WhatsAppRadarService.LOGS,"");
   send(ctx,nm,103,"GRUPO QA","https://maps.google.com/?q=-23.1857,-45.8872");
   SystemClock.sleep(1100);assertEquals(before,prefs.getString(WhatsAppRadarService.LOGS,""));
   send(ctx,nm,104,"GRUPO QA","https://maps.google.com/?q=-23.1341,-46.5765");
   await(()->prefs.getString(WhatsAppRadarService.LOGS,"").contains("[IGNORADO]")&&
     prefs.getString(WhatsAppRadarService.LOGS,"").contains("160,0 km"),"Rota fora do limite não foi descartada");
   System.out.println("RADAR QA: notificação Android, grupo, HTTP normalizado, áudio/ação, deduplicação e rota fora do limite. Métricas injetadas; WhatsApp/OSRM reais não usados.");
  }finally{
   WhatsAppRadarService.silence(ctx);nm.cancelAll();prefs.edit().clear().commit();
  }
 }
 private static void shell(android.app.UiAutomation ui,String command)throws java.io.IOException{
  try(var in=new android.os.ParcelFileDescriptor.AutoCloseInputStream(ui.executeShellCommand(command))){
   byte[] buf=new byte[256];while(in.read(buf)!=-1){}
  }
 }
 private static void send(Context ctx,NotificationManager nm,int id,String group,String link){
  nm.notify("ponto-rota-emulator-input",id,new Notification.Builder(ctx,"qa-input")
   .setSmallIcon(android.R.drawable.ic_dialog_map).setContentTitle(group).setContentText(link).build());
 }
 private static void await(BooleanSupplier condition,String failure){
  long deadline=SystemClock.elapsedRealtime()+12000L;
  while(!condition.getAsBoolean()&&SystemClock.elapsedRealtime()<deadline)SystemClock.sleep(150L);
  assertTrue(failure,condition.getAsBoolean());
 }
}
