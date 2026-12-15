package br.com.pontopedagio.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.location.Location;
import android.os.*;
import android.util.Log;
import android.widget.Toast;
import com.google.android.gms.location.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Locale;

public final class RotaTrackerService extends Service {
    public static final String FILE_NAME = "trilha_corrida_atual.csv";
    private static final String START = "br.com.pontopedagio.app.TRACK_START";
    private static final String STOP = "br.com.pontopedagio.app.TRACK_STOP";
    private static final String CHANNEL = "ponto_rota_tracker";
    private static final int NOTICE = 6901;
    private FusedLocationProviderClient location;
    private HandlerThread writer;
    private LocationCallback callback;
    private volatile boolean accepting;
    private static volatile boolean tracking;

    public static boolean hasLocationPermission(Context c) {
        return c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            || c.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean isTracking() { return tracking; }

    public static boolean start(Context c) {
        if (!hasLocationPermission(c)) return false;
        try {
            c.startForegroundService(new Intent(c, RotaTrackerService.class).setAction(START));
            return true;
        } catch (IllegalStateException | SecurityException e) { return false; }
    }

    public static void stop(Context c) { c.stopService(new Intent(c, RotaTrackerService.class)); }

    @Override public IBinder onBind(Intent i) { return null; }

    @SuppressLint("MissingPermission")
    @Override public int onStartCommand(Intent i, int flags, int startId) {
        String action = i == null ? null : i.getAction();
        if (STOP.equals(action)) { stopSelf(); return START_NOT_STICKY; }
        if (callback != null) return START_NOT_STICKY;
        if (!START.equals(action) || !hasLocationPermission(this)) { stopSelf(); return START_NOT_STICKY; }
        try {
            Notification n = notification();
            if (Build.VERSION.SDK_INT >= 29) startForeground(NOTICE, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
            else startForeground(NOTICE, n);
            location = LocationServices.getFusedLocationProviderClient(this);
            writer = new HandlerThread("PontoRotaTrackerIO");
            writer.start();
            accepting = true;
            tracking = true;
            callback = new LocationCallback() {
                @Override public void onLocationResult(LocationResult result) {
                    if (!accepting) return;
                    try { append(result); }
                    catch (IOException e) {
                        accepting = false;
                        new Handler(getMainLooper()).post(() -> fail("Não foi possível gravar a trilha GPS.", e));
                    }
                }
            };
            LocationRequest request = new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 15000L)
                .setMinUpdateIntervalMillis(10000L).setMinUpdateDistanceMeters(30f)
                .setMaxUpdateAgeMillis(0L).build();
            location.requestLocationUpdates(request, callback, writer.getLooper())
                .addOnFailureListener(e -> { if (accepting) fail("Não foi possível obter a localização.", e); });
        } catch (IllegalStateException | SecurityException e) { fail("Não foi possível iniciar o rastreio.", e); }
        return START_NOT_STICKY;
    }

    private Notification notification() {
        getSystemService(NotificationManager.class).createNotificationChannel(
            new NotificationChannel(CHANNEL, "Rastreio da corrida", NotificationManager.IMPORTANCE_LOW));
        PendingIntent end = PendingIntent.getService(this, 6910,
            new Intent(this, RotaTrackerService.class).setAction(STOP),
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("Ponto Rota: rastreio ativo").setContentText("Trajeto gravado neste aparelho")
            .setVisibility(Notification.VISIBILITY_PRIVATE).setOngoing(true)
            .addAction(new Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel,"ENCERRAR CORRIDA",end).build())
            .build();
    }

    private static final Object CSV_LOCK = new Object();
    private void append(LocationResult result) throws IOException {
        synchronized (CSV_LOCK) {
            if (!accepting) return;
            File path = new File(getFilesDir(), FILE_NAME);
            boolean empty = path.length() == 0;
            try (BufferedWriter out = new BufferedWriter(new OutputStreamWriter(
                    new FileOutputStream(path,true),StandardCharsets.UTF_8))) {
                if (empty) out.write("data_hora,latitude,longitude,velocidade_kmh\n");
                for (Location fix : result.getLocations()) {
                    if (!accepting) break;
                    String speed = fix.hasSpeed() ? String.format(Locale.ROOT,"%.2f",fix.getSpeed()*3.6) : "";
                    out.write(String.format(Locale.ROOT,"%s,%.7f,%.7f,%s\n",
                        Instant.ofEpochMilli(fix.getTime()),fix.getLatitude(),fix.getLongitude(),speed));
                }
            }
        }
    }

    private void fail(String msg, Exception e) {
        Log.w("PontoRotaTracker",msg,e);
        Toast.makeText(this,msg,Toast.LENGTH_LONG).show();
        stopSelf();
    }

    @Override public void onDestroy() {
        accepting = false;
        tracking = false;
        if (location != null && callback != null) location.removeLocationUpdates(callback);
        if (writer != null) writer.quitSafely();
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }
}
