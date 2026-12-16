package br.com.pontopedagio.app;

import android.content.Context;
import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

/** Atualização mensal sem apagar uma base válida quando a fonte falha. */
public final class NationalCatalogRefreshWorker extends Worker {
 public NationalCatalogRefreshWorker(@NonNull Context context,@NonNull WorkerParameters params){super(context,params);}
 @NonNull @Override public Result doWork(){
  try{
   NationalCatalogRepository.RefreshReport report=new NationalCatalogRepository(getApplicationContext()).refresh();
   return report.accepted()?Result.success():Result.retry();
  }catch(RuntimeException ex){return Result.retry();}
 }
}
