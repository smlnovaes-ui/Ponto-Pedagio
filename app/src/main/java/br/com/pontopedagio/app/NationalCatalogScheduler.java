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
  // Retire the daily jobs installed by earlier versions.
  manager.cancelUniqueWork("ponto-tariff-watch-daily");
  manager.cancelUniqueWork("ponto-artesp-watch-daily");
  for(String state:new String[]{"RJ","MG","PR"})manager.cancelUniqueWork("ponto-state-daily-"+state);
  TariffCheckCoordinator.scheduleNext(app);
  manager.enqueueUniquePeriodicWork("ponto-pedagio-national-catalog",ExistingPeriodicWorkPolicy.KEEP,work);
  if(new NationalCatalogRepository(app).shouldRefresh()){
   OneTimeWorkRequest initial=new OneTimeWorkRequest.Builder(NationalCatalogRefreshWorker.class).setConstraints(constraints).setInitialDelay(2,TimeUnit.MINUTES).build();
   manager.enqueueUniqueWork("ponto-pedagio-national-catalog-initial",androidx.work.ExistingWorkPolicy.KEEP,initial);
  }
 }
 public static void requestTariffWatch(Context context){
  TariffCheckCoordinator.request(context);
 }
}
