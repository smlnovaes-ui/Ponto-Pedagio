package br.com.pontopedagio.app;

import android.content.Context;
import androidx.annotation.NonNull;
import androidx.work.*;
import br.com.pontopedagio.core.TariffCheckCalendar;
import java.time.*;
import java.util.concurrent.TimeUnit;

/** Starts the same checks for both the calendar schedule and the driver. */
public final class TariffCheckCoordinator extends Worker {
 public TariffCheckCoordinator(@NonNull Context c,@NonNull WorkerParameters p){super(c,p);}
 @NonNull @Override public Result doWork(){
  Context c=getApplicationContext();boolean monthly=getInputData().getBoolean("monthly",false);
  try{
   if(monthly)scheduleNext(c).getResult().get();
   String id=TariffCheckRuns.begin(c,monthly?"mensal":"manual");
   TollResearchWorker.request(c);
   start(c,id,TariffCheckRuns.FED,TariffWatchWorker.class);
   start(c,id,TariffCheckRuns.SP,ArtespWatchWorker.class);
   for(String state:new String[]{"RJ","MG","PR"})start(c,id,state,StateWatchWorker.class);
   return Result.success();
  }catch(Exception e){android.util.Log.w("PontoRota","Agendamento da conferência interrompido",e);return Result.retry();}
 }
 private static final Constraints NETWORK=new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build();
 private static void start(Context c,String id,String branch,Class<? extends ListenableWorker> worker)throws Exception{
  var wm=WorkManager.getInstance(c);String name="ponto-check-start-"+id+"-"+branch;
  // A coordinator retry must not restart a branch whose first task has already finished.
  if(!wm.getWorkInfosForUniqueWork(name).get().isEmpty())return;
  var data=new Data.Builder().putString("run",id).putString("state",branch)
   .putString("cycle",id+"-"+branch).build();
  var work=new OneTimeWorkRequest.Builder(worker).setInputData(data).setConstraints(NETWORK).build();
  wm.enqueueUniqueWork(name,ExistingWorkPolicy.KEEP,work).getResult().get();
 }
 static Operation scheduleNext(Context context){
  Context c=context.getApplicationContext();Instant now=Instant.now();
  var next=TariffCheckCalendar.next(now);
  long delay=Math.max(0,Duration.between(now,next.toInstant()).toMillis());
  String month=YearMonth.from(next).toString();
  var work=new OneTimeWorkRequest.Builder(TariffCheckCoordinator.class).setInputData(
   new Data.Builder().putBoolean("monthly",true).build()).setInitialDelay(delay,TimeUnit.MILLISECONDS)
   .setConstraints(NETWORK).build();
  return WorkManager.getInstance(c).enqueueUniqueWork("ponto-tariff-month-"+month,ExistingWorkPolicy.KEEP,work);
 }
 static void request(Context context){
  var work=new OneTimeWorkRequest.Builder(TariffCheckCoordinator.class).build();
  WorkManager.getInstance(context.getApplicationContext()).enqueueUniqueWork("ponto-tariff-manual-start",ExistingWorkPolicy.KEEP,work);
 }
}
