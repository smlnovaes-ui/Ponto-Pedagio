package br.com.pontopedagio.app;

import android.os.SystemClock;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class PilotDeviceTest {
 @Test public void gpsWritesAndStopsOnRealService() throws Exception {
  var instrumentation=InstrumentationRegistry.getInstrumentation();
  var context=instrumentation.getTargetContext();
  assertEquals("br.com.pontopedagio.piloto",context.getPackageName());
  assertEquals("Ponto Rota Piloto",context.getApplicationInfo().loadLabel(context.getPackageManager()).toString());
  assertTrue(RotaTrackerService.hasLocationPermission(context));
  // Test data in fresh, isolated emulator only; never clears the phone's tracks.
  File trail=new File(context.getFilesDir(),RotaTrackerService.FILE_NAME);
  Files.deleteIfExists(trail.toPath());
  try(var screen=ActivityScenario.launch(MainActivity.class)){
   AtomicBoolean started=new AtomicBoolean();
   screen.onActivity(activity->started.set(RotaTrackerService.start(activity)));
   assertTrue("Android did not authorize the foreground start",started.get());
   try{
    long limit=SystemClock.elapsedRealtime()+60_000L;
    while(SystemClock.elapsedRealtime()<limit&&(!trail.isFile()||trail.length()<65))SystemClock.sleep(500);
    assertTrue("No location fix received from emulator",trail.isFile());
    var lines=Files.readAllLines(trail.toPath(),StandardCharsets.UTF_8);
    assertEquals("data_hora,latitude,longitude,velocidade_kmh",lines.get(0));
    assertTrue("No GPS row persisted",lines.size()>=2);
    String[] fields=lines.get(1).split(",",-1);
    assertEquals(4,fields.length);
    java.time.Instant.parse(fields[0]);
    assertTrue(Math.abs(Double.parseDouble(fields[1])+22.73)<.15);
    assertTrue(Math.abs(Double.parseDouble(fields[2])+45.12)<.15);
   }finally{
    screen.onActivity(RotaTrackerService::stop);
   }
   long stopped=SystemClock.elapsedRealtime()+6_000L;
   while(RotaTrackerService.isTracking()&&SystemClock.elapsedRealtime()<stopped)SystemClock.sleep(100);
   assertFalse("Tracking service still active after Stop",RotaTrackerService.isTracking());
  }
 }
}
