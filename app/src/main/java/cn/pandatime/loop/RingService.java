package cn.pandatime.loop;
import android.app.*;
import android.content.*;
import android.media.*;
import android.os.*;
import android.util.Log;

/** Keep only the short audio sequence alive. The timer itself uses AlarmManager. */
public final class RingService extends Service {
    static final String TAG="PandaSound", SERVICE="panda_player_v11";
    static final int ID=108;
    static Player active;
    static void cancel(Context c){
        if(active!=null)active.close();
        c.stopService(new Intent(c,RingService.class));
    }
    static void signal(Context c,Cycle s){
        cancel(c);
        if(!s.sound && !s.vibrate)return;
        Context app=c.getApplicationContext();
        if(!s.sound){play(app,s,null);return;}
        try{
            app.startForegroundService(new Intent(app,RingService.class).putExtra("serial",s.serial));
        }catch(RuntimeException ex){
            Log.w(TAG,"Service unavailable, playing directly",ex);
            play(app,s,null);
        }
    }
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        Cycle s=Alarm.live(this);
        if(intent==null || !s.alert || intent.getLongExtra("serial",Long.MIN_VALUE)!=s.serial){
            stopSelf(startId);return START_NOT_STICKY;
        }
        try{
            NotificationChannel ch=new NotificationChannel(SERVICE,"铃声播放状态",NotificationManager.IMPORTANCE_LOW);
            ch.setSound(null,null);ch.enableVibration(false);ch.setShowBadge(false);
            Alarm.nm(this).createNotificationChannel(ch);
            Intent end=new Intent(this,Alarm.class).setAction(Alarm.ACK).putExtra("serial",s.serial);
            Notification n=new Notification.Builder(this,SERVICE).setSmallIcon(R.drawable.status)
                .setContentTitle(s.title()).setContentText("正在播放 · "+Alarm.NAMES[s.tone])
                .setOnlyAlertOnce(true).setOngoing(true)
                .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_DEFERRED)
                .addAction(new Notification.Action.Builder((android.graphics.drawable.Icon)null,"知道了",
                    PendingIntent.getBroadcast(this,9,end,Alarm.FLAGS)).build()).build();
            startForeground(ID,n);
            play(getApplicationContext(),s,this);
        }catch(RuntimeException ex){
            Log.w(TAG,"Playing without service",ex);play(getApplicationContext(),s,null);stopSelf(startId);
        }
        return START_NOT_STICKY;
    }
    @Override public IBinder onBind(Intent intent){return null;}
    @Override public void onDestroy(){
        if(active!=null && active.owner==this)active.close();
        super.onDestroy();
    }
    static void play(Context c,Cycle s,RingService owner){
        if(active!=null)active.close();
        active=new Player(c,s,owner);
        active.start();
    }
    static class Player {
        final Context app;
        final Cycle state;
        final RingService owner;
        final Handler h=new Handler(Looper.getMainLooper());
        MediaPlayer player;
        PowerManager.WakeLock lock;
        AudioFocusRequest focus;
        Vibrator vibrator;
        int count;
        Player(Context c,Cycle s,RingService service){app=c;state=s;owner=service;}
        void start(){
            try{
                lock=app.getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Panda:Ring");
                lock.acquire(35000);
                h.postDelayed(this::finish,33000);
                if(state.vibrate){
                    vibrator=app.getSystemService(VibratorManager.class).getDefaultVibrator();
                    if(vibrator.hasVibrator())vibrator.vibrate(VibrationEffect.createWaveform(new long[]{0,230,110,180},-1),
                        new VibrationAttributes.Builder().setUsage(VibrationAttributes.USAGE_ALARM).build());
                }
            }catch(RuntimeException ex){Log.w(TAG,"Vibration or wake lock unavailable",ex);}
            if(!state.sound){h.postDelayed(this::finish,750);return;}
            try{
                focus=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(Alarm.ATTR).setOnAudioFocusChangeListener(change->{
                        if(change==AudioManager.AUDIOFOCUS_LOSS && active==this)finish();
                    }).build();
                app.getSystemService(AudioManager.class).requestAudioFocus(focus);
            }catch(RuntimeException ex){Log.w(TAG,"Audio focus unavailable",ex);}
            next();
        }
        void next(){
            Cycle current=Alarm.live(app);
            if(active!=this || !current.alert || current.serial!=state.serial || Alarm.now()>=state.due){finish();return;}
            try{
                player=MediaPlayer.create(app,Alarm.SOUNDS[state.tone],Alarm.ATTR,0);
                if(player==null)throw new IllegalStateException("Media resource unavailable");
                float level=state.volume/100f;player.setVolume(level,level);
                player.setOnErrorListener((mp,what,extra)->{Log.e(TAG,"Media error "+what);finish();return true;});
                player.setOnCompletionListener(mp->{
                    if(active!=this||player!=mp)return;
                    Log.i(TAG,"completed "+count);
                    player=null;mp.release();
                    if(count<state.repeats)h.postDelayed(this::next,520);
                    else h.postDelayed(this::finish,180);
                });
                player.start();count++;
                Log.i(TAG,"alarm tone="+state.tone+" play="+count+"/"+state.repeats+" volume="+state.volume+" service="+(owner!=null));
            }catch(RuntimeException ex){Log.e(TAG,"Could not play audio",ex);finish();}
        }
        void finish(){
            if(active!=this)return;
            close();
            if(owner!=null){owner.stopForeground(STOP_FOREGROUND_REMOVE);owner.stopSelf();}
        }
        void close(){
            h.removeCallbacksAndMessages(null);
            if(active==this)active=null;
            if(player!=null){player.release();player=null;}
            if(lock!=null && lock.isHeld())lock.release();
            if(vibrator!=null)vibrator.cancel();
            if(focus!=null)app.getSystemService(AudioManager.class).abandonAudioFocusRequest(focus);
        }
    }
}
