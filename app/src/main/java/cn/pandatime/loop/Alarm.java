package cn.pandatime.loop;
import android.app.*;
import android.content.*;
import android.media.AudioAttributes;
import android.widget.RemoteViews;
import android.os.SystemClock;
import android.os.Handler;
import android.os.Looper;
import android.graphics.Bitmap;
import android.content.res.ColorStateList;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

public final class Alarm extends BroadcastReceiver {
    static final int NOTICE=107, FLAGS=PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT;
    static final String FIRE="cn.pandatime.loop.FIRE", ACK="cn.pandatime.loop.ACK";
    static final String[] NAMES={"清脆风铃","木质敲击","可爱提示音"};
    static final int[] SOUNDS={R.raw.chime,R.raw.wood,R.raw.cute};
    static final AudioAttributes ATTR=new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
    static Runnable changed;
    static final String END="cn.pandatime.loop.END";
    static final String TIMER_CHANNEL="panda_countdown";
    static final int TIMER=109;
    static boolean reminderVisible;
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("cycle",0);}
    static Cycle read(Context c){
        SharedPreferences p=prefs(c); Cycle s=new Cycle();
        s.session=p.getLong("session",0);
        s.repeats=p.getInt("repeats",1);
        s.work=p.getInt("work",1200);s.rest=p.getInt("rest",120);
        s.lastWork=p.getInt("lastWork",s.work!=1200?s.work:1800);
        s.lastRest=p.getInt("lastRest",s.rest!=120?s.rest:300);
        s.sound=p.getBoolean("sound",true);s.vibrate=p.getBoolean("vibrate",true);s.tone=p.getInt("tone",0);
        s.on=p.getBoolean("on",false);s.resting=p.getBoolean("resting",false);
        s.due=p.getLong("due",0);s.left=p.getLong("left",0);s.serial=p.getLong("serial",0);s.alert=p.getBoolean("alert",false);
        return s;
    }
    static void save(Context c,Cycle s){
        prefs(c).edit().putInt("lastWork",s.lastWork).putInt("lastRest",s.lastRest).putLong("session",s.session).putInt("repeats",s.repeats).putInt("work",s.work).putInt("rest",s.rest).putInt("tone",s.tone)
            .putBoolean("sound",s.sound).putBoolean("vibrate",s.vibrate).putBoolean("on",s.on)
            .putBoolean("resting",s.resting).putLong("due",s.due).putLong("left",s.left)
            .putLong("serial",s.serial).putBoolean("alert",s.alert).commit();
    }
    static boolean exact(Context c){return c.getSystemService(AlarmManager.class).canScheduleExactAlarms();}
    static boolean full(Context c){return Build.VERSION.SDK_INT<34 || nm(c).canUseFullScreenIntent();}
    static NotificationManager nm(Context c){return c.getSystemService(NotificationManager.class);}
    static PendingIntent event(Context c){return PendingIntent.getBroadcast(c,1,new Intent(c,Alarm.class).setAction(FIRE),FLAGS);}
    static void schedule(Context c,Cycle s){
        AlarmManager am=c.getSystemService(AlarmManager.class);
        if(!s.on){am.cancel(event(c));return;}
        PendingIntent show=PendingIntent.getActivity(c,2,new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),FLAGS);
        try { am.setAlarmClock(new AlarmManager.AlarmClockInfo(s.due,show),event(c)); }
        catch(SecurityException e){s.pause(System.currentTimeMillis());save(c,s);}
    }
    static void ensureTimerChannel(Context c){
        NotificationManager manager=nm(c);
        if(manager.getNotificationChannel(TIMER_CHANNEL)!=null)return;
        NotificationChannel ch=new NotificationChannel(TIMER_CHANNEL,"循环倒计时",NotificationManager.IMPORTANCE_DEFAULT);
        ch.setDescription("在通知栏查看剩余时间或结束循环");
        ch.setSound(null,null);
        ch.enableVibration(false);
        ch.setShowBadge(false);
        ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        manager.createNotificationChannel(ch);
    }
    static boolean timerEnabled(Context c){
        ensureTimerChannel(c);
        return nm(c).areNotificationsEnabled() &&
            nm(c).getNotificationChannel(TIMER_CHANNEL).getImportance()!=NotificationManager.IMPORTANCE_NONE;
    }
    static Notification.Action endAction(Context c,Cycle s){
        Intent end=new Intent(c,Alarm.class).setAction(END)
            .setData(Uri.parse("panda://end/"+s.session)).putExtra("session",s.session);
        PendingIntent action=PendingIntent.getBroadcast(c,10,end,FLAGS);
        return new Notification.Action.Builder((android.graphics.drawable.Icon)null,"结束循环",action).build();
    }
    static void end(Context c,long session){
        Cycle s=read(c);
        if(!s.endSession(session))return;
        cancelTest(c);
        update(c,s);
    }
    private static final Handler progress=new Handler(Looper.getMainLooper());
    private static final Bitmap[] icons=new Bitmap[2];
    private static RemoteViews timerView(Context c,Cycle s,boolean big,String next,String time){
        RemoteViews v=new RemoteViews(c.getPackageName(),big?R.layout.timer_expanded:R.layout.timer_small);
        long left=s.remaining(now());
        int ink=c.getColor(s.resting?R.color.rest_ink:R.color.focus_ink);
        int fill=c.getColor(s.resting?R.color.rest_bar:R.color.focus_bar);
        v.setChronometerCountDown(R.id.remaining,true);
        v.setChronometer(R.id.remaining,SystemClock.elapsedRealtime()+left,null,true);
        v.setTextColor(R.id.remaining,ink);
        if(left>=3600000L)v.setTextViewTextSize(R.id.remaining,android.util.TypedValue.COMPLEX_UNIT_DIP,big?22:18);
        v.setTextViewText(R.id.next_phase,"后"+next);
        v.setTextColor(R.id.next_phase,ink);
        if(big)v.setTextViewText(R.id.estimate, "预计 "+time+" "+next);
        int index=s.resting?1:0;
        if(icons[index]==null)icons[index]=Artwork.mascot(c,s.resting);
        v.setImageViewBitmap(R.id.mascot,icons[index]);
        v.setProgressBar(R.id.track,s.seconds()*1000,(int)Math.min(s.seconds()*1000L,left),false);
        v.setColorStateList(R.id.track,"setProgressTintList",ColorStateList.valueOf(fill));
        return v;
    }
    static void countdown(Context c,Cycle s){
        progress.removeCallbacksAndMessages(null);
        if(!s.on){nm(c).cancel(TIMER);return;}
        if(!timerEnabled(c))return;
        PendingIntent home=PendingIntent.getActivity(c,2,new Intent(c,MainActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),FLAGS);
        String time=android.text.format.DateFormat.format("HH:mm",s.due).toString();
        String stage=s.resting?"休息中":"专注中";
        String next=s.resting?"开始专注":"开始休息";
        // SystemUI ticks the chronometer, even if our process is reclaimed.
        Notification n=new Notification.Builder(c,TIMER_CHANNEL)
            .setSmallIcon(R.drawable.status).setColor(s.resting?0xff008767:0xff184d9b)
            .setStyle(new Notification.DecoratedCustomViewStyle())
            .setCustomContentView(timerView(c,s,false,next,time))
            .setCustomBigContentView(timerView(c,s,true,next,time))
            .setContentTitle(stage+" · 剩余时间").setContentText(time+" "+next)
            .setWhen(s.due).setShowWhen(false)
            .setCategory(Notification.CATEGORY_STOPWATCH).setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(true).setOnlyAlertOnce(true).setContentIntent(home)
            .addAction(endAction(c,s)).build();
        nm(c).notify(TIMER,n);
        // Only redraw the bar while the screen is awake. Android ticks the time itself.
        Context app=c.getApplicationContext();
        long due=s.due;
        long step=Math.max(1000,Math.min(15000,s.seconds()*1000L/120));
        progress.postDelayed(new Runnable(){
            public void run(){
                Cycle current=read(app);
                if(!current.on || current.due!=due || now()>=due)return;
                if(!app.getSystemService(PowerManager.class).isInteractive()){
                    progress.postDelayed(this,5000);return;
                }
                boolean visible=false;
                for(android.service.notification.StatusBarNotification sb: nm(app).getActiveNotifications()){
                    if(sb.getId()==TIMER){visible=true;break;}
                }
                if(visible)countdown(app,current);
            }
        },step);
    }
    static void update(Context c,Cycle s){
        save(c,s);schedule(c,s);countdown(c,s);
        if(!s.alert && live(c).serial>=0){RingService.cancel(c);nm(c).cancel(NOTICE);}
    }
    static final String TEST="cn.pandatime.loop.TEST";
    static long now(){return System.currentTimeMillis();}
    static PendingIntent testEvent(Context c){
        return PendingIntent.getBroadcast(c,8,new Intent(c,Alarm.class).setAction(TEST),FLAGS);
    }
    static void cancelTest(Context c){
        c.getSystemService(AlarmManager.class).cancel(testEvent(c));
        if(prefs(c).getLong("testUntil",0)>0 && !read(c).alert){
            nm(c).cancel(NOTICE);RingService.cancel(c);
        }
        prefs(c).edit().remove("testAt").remove("testUntil").commit();
    }
    static boolean test(Context c){
        cancelTest(c);
        long when=now()+10000;
        PendingIntent show=PendingIntent.getActivity(c,2,new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),FLAGS);
        prefs(c).edit().putLong("testAt",when).commit();
        try{
            c.getSystemService(AlarmManager.class).setAlarmClock(new AlarmManager.AlarmClockInfo(when,show),testEvent(c));
            return true;
        }catch(SecurityException ex){cancelTest(c);return false;}
    }
    static Cycle live(Context c){
        Cycle s=read(c);
        long until=prefs(c).getLong("testUntil",0);
        if(until>now() && !s.alert){
            s.on=s.alert=true;s.resting=false;s.serial=-until;s.due=until;
        }
        return s;
    }
    static void ack(Context c,long serial){
        Cycle s=live(c);
        if(s.serial!=serial || !s.alert)return;
        if(serial<0){cancelTest(c);return;}
        s.alert=false;save(c,s);RingService.cancel(c);nm(c).cancel(NOTICE);countdown(c,s);
    }
    static String channel(Context c,Cycle s){
        String id="panda_alarm_v11";
        if(nm(c).getNotificationChannel(id)==null){
            NotificationChannel ch=new NotificationChannel(id,"循环与锁屏提醒",NotificationManager.IMPORTANCE_HIGH);
            ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            ch.setShowBadge(false);
            ch.setSound(null,null);ch.enableVibration(false);
            nm(c).createNotificationChannel(ch);
        }
        return id;
    }
    static boolean notifications(Context c,Cycle s){
        return nm(c).areNotificationsEnabled() && nm(c).getNotificationChannel(channel(c,s)).getImportance()!=0;
    }
    static void notifyNow(Context c,Cycle s){
        RingService.signal(c,s);
        if((changed!=null || reminderVisible) && c.getSystemService(PowerManager.class).isInteractive()){
            nm(c).cancel(NOTICE);
            if(changed!=null)changed.run();
            return;
        }
        Intent i=new Intent(c,Reminder.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra("serial",s.serial);
        PendingIntent view=PendingIntent.getActivity(c,3,i,FLAGS);
        Intent done=new Intent(c,Alarm.class).setAction(ACK).setData(Uri.parse("panda://close/"+s.serial)).putExtra("serial",s.serial);
        PendingIntent close=PendingIntent.getBroadcast(c,4,done,FLAGS);
        String message=s.serial<0 && s.sound?NAMES[s.tone]+" · "+s.repeats+" 次":s.message();
        Notification.Builder notice=new Notification.Builder(c,channel(c,s)).setSmallIcon(R.drawable.status)
            .setContentTitle(s.title()).setContentText(message).setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC).setColor(s.resting?0xff008767:0xff184d9b)
            .setContentIntent(view).setFullScreenIntent(view,true).setDeleteIntent(close)
            .addAction(new Notification.Action.Builder((android.graphics.drawable.Icon)null,"知道了",close).build())
            .setTimeoutAfter(Math.max(1000,s.due-System.currentTimeMillis()));
        if(s.serial>=0)notice.addAction(endAction(c,s));
        nm(c).notify(NOTICE,notice.build());
        if(changed!=null)changed.run();
    }
    static void check(Context c,boolean reschedule){
        Cycle s=read(c);
        if(s.advance(System.currentTimeMillis())){
            cancelTest(c);update(c,s);if(s.on)notifyNow(c,s);
        }else if(reschedule && s.on){schedule(c,s);countdown(c,s);}
    }
    @Override public void onReceive(Context c,Intent i){
        if(END.equals(i.getAction()))end(c,i.getLongExtra("session",-1));
        else if(ACK.equals(i.getAction()))ack(c,i.getLongExtra("serial",-1));
        else if(TEST.equals(i.getAction())){
            long when=prefs(c).getLong("testAt",0);
            if(when==0 || Math.abs(when-now())>60000 || read(c).alert){cancelTest(c);return;}
            prefs(c).edit().remove("testAt").putLong("testUntil",now()+60000).commit();
            notifyNow(c,live(c));
        }else check(c,true);
    }
}
