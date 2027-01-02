package cn.pandatime.loop;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.graphics.*;

public final class Reminder extends Screen {
    long serial;
    TextView remaining;
    Cycle s;
    final Runnable tick=new Runnable(){
        public void run(){
            Alarm.check(Reminder.this,false);
            Cycle n=Alarm.live(Reminder.this);
            if(!n.on||!n.alert){finishAndRemoveTask();return;}
            if(serial!=n.serial){serial=n.serial;s=n;board.removeAllViews();if(w>0)render();}
            if(remaining!=null && s.serial>=0)remaining.setText((s.resting?"休息中  ":"专注中  ")+Cycle.time(n.remaining(System.currentTimeMillis())));
            handler.postDelayed(this,300);
        }
    };
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        s=Alarm.live(this);serial=s.serial;
        setShowWhenLocked(true);setTurnScreenOn(true);
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0,this::close);
        if(!s.alert||!s.on)finishAndRemoveTask();
    }
    @Override public void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);handler.removeCallbacks(tick);tick.run();}
    void close(){Alarm.ack(this,serial);finishAndRemoveTask();}
    @Override public void onResume(){super.onResume();Alarm.reminderVisible=true;handler.removeCallbacks(tick);tick.run();}
    @Override public void onPause(){Alarm.reminderVisible=false;handler.removeCallbacks(tick);super.onPause();}
    @Override void render(){
        if(s==null)return;
        boolean rest=s.resting;
        int pad=(h-u(1040))/2,c=w/2;
        int accent=rest?0xff008767:0xff184d9b;
        root.setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
            rest?new int[]{MINT,0xffd9f9ee,0xffc5f1e2}:new int[]{0xfff1f7ff,0xffe3eefe,0xffcedff9}));
        put(new Artwork(this,Artwork.GARDEN),0,0,w,h).blue=!rest;
        put(new Artwork(this,Artwork.STRETCH),c-u(280),pad+u(44),u(560),u(389)).blue=!rest;
        boolean test=s.serial<0;
        label(s.title(),51,u(20),pad+u(428),w-u(40),u(78),INK,true);
        label(test?(s.sound?Alarm.NAMES[s.tone]+" · "+s.repeats+" 次":s.mode()):(rest?"休息 ":"专注 ")+Cycle.duration(s.seconds())+"，",31,u(28),pad+u(523),w-u(56),u(50),INK,false);
        label(test?"测试不改变循环时间":rest?"放松一下吧 ♡":"继续加油吧 ♡",31,0,pad+u(568),w,u(50),INK,false);
        int y=pad+u(649);
        View card=put(new View(this),c-u(245),y,u(490),u(138));card.setBackground(bg(0xd0ffffff,u(49)));
        View dot=put(new View(this),c-u(218),y+u(24),u(90),u(90));dot.setBackground(bg(rest?PALE:0xffe3efff,u(46)));
        img(rest?R.drawable.eye:R.drawable.clock,c-u(201),y+u(41),u(56),u(56));
        label(test?"检查提醒":rest?"远眺 "+Math.min(20,s.rest)+" 秒":"专注一下",30,c-u(101),y+u(22),u(332),u(49),INK,true).setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        label(test?"确认声音、振动和亮屏":rest?"看看远处，放松眼睛～":"坐直身体，放松肩膀～",23,c-u(101),y+u(76),u(330),u(39),SUB,false).setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        remaining=label("",23,0,pad+u(799),w,u(44),accent,false);
        if(!test){
            TextView stop=label("结束循环",28,c-u(244),pad+u(862),u(223),u(94),accent,true);
            android.graphics.drawable.GradientDrawable outline=bg(0xfaffffff,u(48));
            outline.setStroke(dp(1.5f),accent);
            stop.setBackground(outline);
            tap(stop,"结束循环并停止提醒",()->{Alarm.end(this,s.session);finishAndRemoveTask();});
        }
        TextView ok=label("知道了",31,test?c-u(218):c-u(3),pad+u(862),test?u(436):u(247),u(94),Color.WHITE,true);
        ok.setBackground(bg(accent,u(48)));tap(ok,"知道了，关闭本次提醒",this::close);
    }
}
