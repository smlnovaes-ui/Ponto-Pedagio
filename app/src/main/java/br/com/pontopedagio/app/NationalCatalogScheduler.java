package br.com.pontopedagio.app;

import android.content.Context;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import java.util.concurrent.TimeUnit;

/** Mantém uma atualização mensal, além do botão manual no aplicativo. */
public final class NationalCatalogScheduler {
 private NationalCatalogScheduler(){}
 public static void ensure(Context context){
  Constraints constraints=new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build();
  PeriodicWorkRequest work=new PeriodicWorkRequest.Builder(NationalCatalogRefreshWorker.class,30,TimeUnit.DAYS)
   .setConstraints(constraints).build();
  WorkManager.getInstance(context.getApplicationContext()).enqueueUniquePeriodicWork(
   "ponto-pedagio-national-catalog",ExistingPeriodicWorkPolicy.KEEP,work);
 }
}
