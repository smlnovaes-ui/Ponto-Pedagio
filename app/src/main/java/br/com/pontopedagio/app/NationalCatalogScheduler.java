package br.com.pontopedagio.app;

import android.content.Context;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.PeriodicWorkRequest;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;
import java.util.concurrent.TimeUnit;

/** Mantém uma atualização mensal, além do botão manual no aplicativo. */
public final class NationalCatalogScheduler {
 private NationalCatalogScheduler(){}
 public static void ensure(Context context){
  Constraints constraints=new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build();
  PeriodicWorkRequest work=new PeriodicWorkRequest.Builder(NationalCatalogRefreshWorker.class,30,TimeUnit.DAYS)
   .setConstraints(constraints).build();
  android.content.Context app=context.getApplicationContext();
  WorkManager manager=WorkManager.getInstance(app);
  StateWatchWorker.schedule(app,false);
  manager.enqueueUniquePeriodicWork("ponto-pedagio-national-catalog",ExistingPeriodicWorkPolicy.KEEP,work);
  PeriodicWorkRequest tariffWatch=new PeriodicWorkRequest.Builder(TariffWatchWorker.class,24,TimeUnit.HOURS)
   .setConstraints(constraints).build();
  manager.enqueueUniquePeriodicWork("ponto-tariff-watch-daily",ExistingPeriodicWorkPolicy.KEEP,tariffWatch);
  PeriodicWorkRequest stateWatch=new PeriodicWorkRequest.Builder(ArtespWatchWorker.class,24,TimeUnit.HOURS)
   .setConstraints(constraints).build();
  manager.enqueueUniquePeriodicWork("ponto-artesp-watch-daily",ExistingPeriodicWorkPolicy.KEEP,stateWatch);
  if(new NationalCatalogRepository(app).shouldRefresh()){
   OneTimeWorkRequest initial=new OneTimeWorkRequest.Builder(NationalCatalogRefreshWorker.class).setConstraints(constraints).setInitialDelay(2,TimeUnit.MINUTES).build();
   manager.enqueueUniqueWork("ponto-pedagio-national-catalog-initial",androidx.work.ExistingWorkPolicy.KEEP,initial);
  }
 }
 public static void requestTariffWatch(Context context){
  StateWatchWorker.schedule(context,true);
  var work=new OneTimeWorkRequest.Builder(TariffWatchWorker.class)
   .setConstraints(new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build();
  WorkManager.getInstance(context.getApplicationContext()).enqueueUniqueWork("ponto-tariff-watch-manual",
   androidx.work.ExistingWorkPolicy.KEEP,work);
  var state=new OneTimeWorkRequest.Builder(ArtespWatchWorker.class)
   .setConstraints(new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build();
  WorkManager.getInstance(context.getApplicationContext()).enqueueUniqueWork("ponto-artesp-watch-manual",
   androidx.work.ExistingWorkPolicy.KEEP,state);
 }
}
