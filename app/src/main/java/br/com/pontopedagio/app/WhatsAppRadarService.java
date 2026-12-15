package br.com.pontopedagio.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import androidx.core.content.ContextCompat;
import com.google.android.gms.location.*;
import com.google.android.gms.tasks.*;
import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;

public final class WhatsAppRadarService extends NotificationListenerService {
    public static final String PREFS="ponto_rota_prefs", GROUP="grupo_whatsapp",
        MAX_KM="max_km", MAX_MIN="max_min", LOGS="radar_logs", ENABLED="radar_enabled",
        EXTERNAL="radar_external_routing", START_TRACKING="br.com.pontopedagio.app.START_TRACKING";
    private static final String STOP="br.com.pontopedagio.app.STOP_RADAR_SOUND",
        CHANNEL="ponto_rota_radar";
    private static final int ALERT=6902;
    private static final Pattern LINK=Pattern.compile("(?i)(?:https?://|(?<![\\w./-])(?:maps\\.google\\.com|maps\\.app\\.goo\\.gl)/)[^\\s<>\"\\]]+");
    private static final String NUM="(-?\\d{1,3}\\.\\d+)";
    private static final Pattern COORDS=Pattern.compile(NUM+"\\s*,\\s*"+NUM),
        PLACE=Pattern.compile("!3d"+NUM+"!4d"+NUM);
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService executor=new ThreadPoolExecutor(1,1,0,TimeUnit.SECONDS,
        new ArrayBlockingQueue<>(8),new ThreadPoolExecutor.DiscardPolicy());
    private final LinkedHashMap<String,Long> seen=new LinkedHashMap<>();
    private volatile boolean connected;
    private static volatile boolean qaSiren, qaListenerConnected;
    private static final java.util.concurrent.atomic.AtomicInteger qaDeliveries=new java.util.concurrent.atomic.AtomicInteger();
    static boolean listenerConnectedForQa(){return BuildConfig.RADAR_EMULATOR_TEST&&qaListenerConnected;}
    static int notificationDeliveriesForQa(){return BuildConfig.RADAR_EMULATOR_TEST?qaDeliveries.get():0;}
    static boolean sirenActiveForQa(){return BuildConfig.RADAR_EMULATOR_TEST && qaSiren;}
    private MediaPlayer player; private AudioManager audio; private int previousVolume=-1;
    private final Runnable autoStop=this::stopSound;
    private final BroadcastReceiver mute=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent i){stopSound();}
    };

    public static void silence(Context c){c.sendBroadcast(new Intent(STOP).setPackage(c.getPackageName()));}
    private SharedPreferences prefs(){return getSharedPreferences(PREFS,MODE_PRIVATE);}
    private boolean enabled(){return connected && prefs().getBoolean(ENABLED,false);}
    private boolean authorized(){return enabled() && prefs().getBoolean(EXTERNAL,false);}

    @Override public void onCreate(){
        super.onCreate();
        ContextCompat.registerReceiver(this,mute,new IntentFilter(STOP),ContextCompat.RECEIVER_NOT_EXPORTED);
    }
    @Override public void onListenerConnected(){connected=true;if(BuildConfig.RADAR_EMULATOR_TEST)qaListenerConnected=true;}
    @Override public void onListenerDisconnected(){connected=false;if(BuildConfig.RADAR_EMULATOR_TEST)qaListenerConnected=false;main.post(this::stopSound);}
    @Override public void onDestroy(){
        connected=false;if(BuildConfig.RADAR_EMULATOR_TEST)qaListenerConnected=false;executor.shutdownNow();stopSound();unregisterReceiver(mute);super.onDestroy();
    }

    @Override public void onNotificationPosted(StatusBarNotification sbn){
        if(!enabled() || sbn==null)return;
        boolean emulatorEvent=BuildConfig.RADAR_EMULATOR_TEST && getPackageName().equals(sbn.getPackageName())
            && "ponto-rota-emulator-input".equals(sbn.getTag());
        if(BuildConfig.RADAR_EMULATOR_TEST && emulatorEvent)qaDeliveries.incrementAndGet();
        if(!emulatorEvent && !(sbn.getPackageName().equals("com.whatsapp")||sbn.getPackageName().equals("com.whatsapp.w4b")))return;
        Notification n=sbn.getNotification();
        if(n==null || n.extras==null || (n.flags & Notification.FLAG_GROUP_SUMMARY)!=0)return;
        Bundle e=n.extras;
        String group=prefs().getString(GROUP,"").trim();
        if(!group.isEmpty() && !group.equalsIgnoreCase(value(e,Notification.EXTRA_TITLE).trim()) &&
            !group.equalsIgnoreCase(value(e,Notification.EXTRA_CONVERSATION_TITLE).trim()))return;
        Matcher links=LINK.matcher(value(e,Notification.EXTRA_TEXT)+"\n"+value(e,Notification.EXTRA_BIG_TEXT));
        for(int count=0;count<5 && links.find();count++){
            String raw=links.group().replaceFirst("[).,;!]+$","");
            if(raw.length()>1500)continue;
            try{
                URI u=URI.create(secureMapLink(raw));
                if(allowed(u)){
                    long posted=SystemClock.elapsedRealtime();
                    executor.execute(()->evaluate(u,posted,emulatorEvent));return;
                }
            }catch(IllegalArgumentException ignored){}
        }
    }

    static String secureMapLink(String raw){
        if(raw.regionMatches(true,0,"https://",0,8))return raw;
        if(raw.regionMatches(true,0,"http://",0,7))return "https://"+raw.substring(7);
        return "https://"+raw;
    }
    private static String value(Bundle b,String key){
        CharSequence s=b.getCharSequence(key);return s==null?"":s.toString();
    }
    private static boolean allowed(URI u){
        if(!"https".equalsIgnoreCase(u.getScheme()) || u.getHost()==null ||
            u.getUserInfo()!=null || (u.getPort()!=-1 && u.getPort()!=443))return false;
        String host=u.getHost().toLowerCase(Locale.ROOT),path=u.getPath();
        return host.equals("maps.app.goo.gl") || host.equals("maps.google.com") ||
            ((host.equals("www.google.com") || host.equals("google.com")) &&
             path!=null && (path.equals("/maps") || path.startsWith("/maps/")));
    }
    private static double[] point(URI u){
        Uri android=Uri.parse(u.toString());
        Matcher m=COORDS.matcher(String.valueOf(android.getQueryParameter("q")));
        if(!m.matches())m=COORDS.matcher(String.valueOf(android.getQueryParameter("query")));
        if(!m.matches()){
            m=PLACE.matcher(String.valueOf(u.getPath()));
            if(!m.find())return null;
        }
        double lat=Double.parseDouble(m.group(1)),lon=Double.parseDouble(m.group(2));
        return Math.abs(lat)<=90 && Math.abs(lon)<=180?new double[]{lat,lon}:null;
    }
    private static HttpsURLConnection connect(URI u)throws IOException{
        var c=(HttpsURLConnection)u.toURL().openConnection();
        c.setInstanceFollowRedirects(false);c.setConnectTimeout(4500);c.setReadTimeout(6000);return c;
    }
    private double[] resolve(URI u)throws IOException{
        for(int hop=0;hop<5 && authorized() && allowed(u);hop++){
            double[] p=point(u);if(p!=null)return p;
            if(hop==0 && !"maps.app.goo.gl".equalsIgnoreCase(u.getHost()))return null;
            HttpsURLConnection c=connect(u);
            try{
                int status=c.getResponseCode();String next=c.getHeaderField("Location");
                if(status<300 || status>=400 || next==null)return null;
                u=u.resolve(next);
            }finally{c.disconnect();}
        }
        return null;
    }
    private static String pair(double a,double b){return String.format(Locale.ROOT,"%.6f,%.6f",a,b);}
    private double[] route(double lat,double lon,double[] dest)throws Exception{
        String base=BuildConfig.MAP_ROUTER.trim().replaceFirst("/+$","");
        if(base.isEmpty())base="https://router.project-osrm.org";
        if(!base.endsWith("/route/v1/driving"))base+="/route/v1/driving";
        URI u=URI.create(base+"/"+pair(lon,lat)+";"+pair(dest[1],dest[0])+"?overview=false");
        if(!"https".equalsIgnoreCase(u.getScheme()) || u.getHost()==null || u.getUserInfo()!=null ||
                u.getFragment()!=null)throw new IOException("Roteador inválido");
        HttpsURLConnection c=connect(u);
        try{
            if(c.getResponseCode()!=200)throw new IOException("Roteador indisponível");
            try(InputStream in=c.getInputStream();ByteArrayOutputStream body=new ByteArrayOutputStream()){
                byte[] buf=new byte[4096];int n;
                while((n=in.read(buf))!=-1){
                    if(body.size()+n>262144)throw new IOException("Resposta muito grande");
                    body.write(buf,0,n);
                }
                JSONObject json=new JSONObject(new String(body.toByteArray(),StandardCharsets.UTF_8));
                if(!json.getString("code").equals("Ok"))throw new IOException("Sem rota");
                JSONObject first=json.getJSONArray("routes").getJSONObject(0);
                double km=first.getDouble("distance")/1000.0,min=first.getDouble("duration")/60.0;
                if(!Double.isFinite(km)||!Double.isFinite(min)||km<0||min<0)throw new IOException("Rota inválida");
                return new double[]{km,min};
            }
        }finally{c.disconnect();}
    }
    private double limit(String key,double fallback){
        try{
            double n=Double.parseDouble(prefs().getString(key,Double.toString(fallback)));
            return Double.isFinite(n)&&n>0?n:fallback;
        }catch(IllegalArgumentException|ClassCastException e){return fallback;}
    }

    @SuppressLint("MissingPermission")
    private void evaluate(URI uri,long posted,boolean emulatorEvent){
        if(!enabled() || SystemClock.elapsedRealtime()-posted>=30000)return;
        if(!authorized()){log(false,"roteamento externo não autorizado");return;}
        try{
            double[] dest=resolve(uri);
            if(dest==null){log(false,"link sem coordenada explícita");return;}
            long now=SystemClock.elapsedRealtime();
            seen.values().removeIf(t->now-t>=30000);
            if(seen.putIfAbsent(pair(dest[0],dest[1]),now)!=null)return;
            // Emulation only: exercise Android notification transport and alert actions
            // without user messages, location upload or a public routing endpoint.
            if(BuildConfig.RADAR_EMULATOR_TEST && emulatorEvent){
                boolean near=dest[1]>-46;
                decide(dest,near?100.3:160.0,near?65.0:80.0);return;
            }
            if(!RotaTrackerService.hasLocationPermission(this)){log(false,"localização não autorizada");return;}
            CancellationTokenSource token=new CancellationTokenSource();
            android.location.Location here;
            try{
                here=Tasks.await(LocationServices.getFusedLocationProviderClient(this)
                    .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY,token.getToken()),12,TimeUnit.SECONDS);
            }finally{token.cancel();}
            if(here==null){log(false,"localização indisponível; confira a permissão do radar");return;}
            if(!authorized())return;
            double[] metrics=route(here.getLatitude(),here.getLongitude(),dest);
            decide(dest,metrics[0],metrics[1]);
        }catch(InterruptedException e){Thread.currentThread().interrupt();}
        catch(Exception e){if(enabled())log(false,"localização ou rota indisponível");}
    }

    private void decide(double[] dest,double km,double min){
        String summary=String.format(Locale.forLanguageTag("pt-BR"),"%.1f km, %.1f min",km,min);
        if(km<limit(MAX_KM,120) && min<limit(MAX_MIN,90))main.post(()->alert(dest,summary));
        else log(false,summary);
    }
    private synchronized void log(boolean fired,String msg){
        ArrayList<String> lines=new ArrayList<>();
        lines.add((fired?"[TOCOU] ":"[IGNORADO] ")+OffsetDateTime.now().withNano(0)+" • "+msg);
        for(String s:prefs().getString(LOGS,"").split("\n"))if(!s.isEmpty()&&lines.size()<20)lines.add(s);
        prefs().edit().putString(LOGS,String.join("\n",lines)).apply();
    }

    private void alert(double[] dest,String summary){
        if(!authorized())return;
        NotificationManager nm=getSystemService(NotificationManager.class);
        if(!nm.areNotificationsEnabled()){log(false,summary+" • notificações desativadas");return;}
        NotificationChannel channel=new NotificationChannel(CHANNEL,"Radar WhatsApp",NotificationManager.IMPORTANCE_HIGH);
        channel.setSound(null,null);channel.enableVibration(true);nm.createNotificationChannel(channel);
        if(nm.getNotificationChannel(CHANNEL).getImportance()==NotificationManager.IMPORTANCE_NONE){
            log(false,summary+" • canal desativado");return;
        }
        String p=pair(dest[0],dest[1]);int flags=PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT;
        PendingIntent gps=PendingIntent.getActivity(this,6903,new Intent(Intent.ACTION_VIEW,Uri.parse("geo:"+p+"?q="+p)),flags);
        PendingIntent stop=PendingIntent.getBroadcast(this,6904,new Intent(STOP).setPackage(getPackageName()),flags);
        PendingIntent track=PendingIntent.getActivity(this,6905,new Intent(this,MainActivity.class)
            .setAction(START_TRACKING).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP),flags);
        nm.notify(ALERT,new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_map)
            .setContentTitle("Destino dentro do limite").setContentText(summary).setVisibility(Notification.VISIBILITY_PRIVATE)
            .setDeleteIntent(stop).setAutoCancel(true)
            .addAction(new Notification.Action.Builder(android.R.drawable.ic_menu_mapmode,"ABRIR GPS",gps).build())
            .addAction(new Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel,"PARAR SOM",stop).build())
            .addAction(new Notification.Action.Builder(android.R.drawable.ic_menu_mylocation,"RASTREAR ROTA",track).build()).build());
        startSound(summary,nm);
    }

    private void startSound(String summary,NotificationManager nm){
        stopSound();
        // Do not change the system's Do Not Disturb policy.
        int filter=nm.getCurrentInterruptionFilter();
        if(filter==NotificationManager.INTERRUPTION_FILTER_NONE || filter==NotificationManager.INTERRUPTION_FILTER_PRIORITY){
            log(false,summary+" • alerta visual; Não Perturbe ativo");return;
        }
        try{
            audio=getSystemService(AudioManager.class);
            Uri sound=RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            if(sound==null)throw new IOException("Sem toque de alarme");
            player=new MediaPlayer();
            player.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            player.setDataSource(this,sound);player.setLooping(true);
            player.setOnErrorListener((p,what,extra)->{
                if(p==player){stopSound();log(false,summary+" • áudio indisponível");}return true;
            });
            player.setOnPreparedListener(p->{
                if(p!=player || !authorized()){if(p==player)stopSound();return;}
                try{
                    int old=audio.getStreamVolume(AudioManager.STREAM_ALARM);
                    try{
                        audio.setStreamVolume(AudioManager.STREAM_ALARM,audio.getStreamMaxVolume(AudioManager.STREAM_ALARM),0);
                        previousVolume=old;
                    }catch(SecurityException ignored){}
                    p.start();if(BuildConfig.RADAR_EMULATOR_TEST)qaSiren=true;log(true,summary);
                }catch(RuntimeException e){stopSound();log(false,summary+" • áudio indisponível");}
            });
            player.prepareAsync();main.postDelayed(autoStop,60000L);
        }catch(IOException|RuntimeException e){stopSound();log(false,summary+" • áudio indisponível");}
    }
    private void stopSound(){
        if(BuildConfig.RADAR_EMULATOR_TEST)qaSiren=false;
        main.removeCallbacks(autoStop);
        if(player!=null){player.release();player=null;}
        if(audio!=null && previousVolume>=0){
            try{
                if(audio.getStreamVolume(AudioManager.STREAM_ALARM)==audio.getStreamMaxVolume(AudioManager.STREAM_ALARM))
                    audio.setStreamVolume(AudioManager.STREAM_ALARM,previousVolume,0);
            }catch(SecurityException ignored){}
        }
        previousVolume=-1;
    }
}
