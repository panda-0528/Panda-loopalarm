package cn.pandatime.loop;
import android.app.*;
import android.content.*;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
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
    static boolean reminderVisible;
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("cycle",0);}
    static Cycle read(Context c){
        SharedPreferences p=prefs(c); Cycle s=new Cycle();
        s.repeats=p.getInt("repeats",1);s.volume=p.getInt("volume",100);
        s.work=p.getInt("work",1200);s.rest=p.getInt("rest",300);
        s.sound=p.getBoolean("sound",true);s.vibrate=p.getBoolean("vibrate",true);s.tone=p.getInt("tone",0);
        s.on=p.getBoolean("on",false);s.resting=p.getBoolean("resting",false);
        s.due=p.getLong("due",0);s.left=p.getLong("left",0);s.serial=p.getLong("serial",0);s.alert=p.getBoolean("alert",false);
        return s;
    }
    static void save(Context c,Cycle s){
        prefs(c).edit().putInt("repeats",s.repeats).putInt("volume",s.volume).putInt("work",s.work).putInt("rest",s.rest).putInt("tone",s.tone)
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
    static void update(Context c,Cycle s){
        save(c,s);schedule(c,s);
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
        s.alert=false;save(c,s);RingService.cancel(c);nm(c).cancel(NOTICE);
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
        Notification n=new Notification.Builder(c,channel(c,s)).setSmallIcon(R.drawable.status)
            .setContentTitle(s.title()).setContentText(message).setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC).setColor(0xff27a989)
            .setContentIntent(view).setFullScreenIntent(view,true).setDeleteIntent(close)
            .addAction(new Notification.Action.Builder((android.graphics.drawable.Icon)null,"知道了",close).build())
            .setTimeoutAfter(Math.max(1000,s.due-System.currentTimeMillis())).build();
        nm(c).notify(NOTICE,n);
        if(changed!=null)changed.run();
    }
    static void check(Context c,boolean reschedule){
        Cycle s=read(c);
        if(s.advance(System.currentTimeMillis())){
            cancelTest(c);update(c,s);if(s.on)notifyNow(c,s);
        }else if(reschedule && s.on)schedule(c,s);
    }
    @Override public void onReceive(Context c,Intent i){
        if(ACK.equals(i.getAction()))ack(c,i.getLongExtra("serial",-1));
        else if(TEST.equals(i.getAction())){
            long when=prefs(c).getLong("testAt",0);
            if(when==0 || Math.abs(when-now())>60000 || read(c).alert){cancelTest(c);return;}
            prefs(c).edit().remove("testAt").putLong("testUntil",now()+60000).commit();
            notifyNow(c,live(c));
        }else check(c,true);
    }
}
