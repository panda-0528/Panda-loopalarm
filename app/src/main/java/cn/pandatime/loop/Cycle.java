package cn.pandatime.loop;
import java.util.Locale;

final class Cycle {
    int work=1200, rest=120, tone, repeats=1;
    int lastWork=1800, lastRest=300;
    void select(boolean breakTime,int seconds,boolean custom,long now){
        if(seconds<5 || seconds>10859)throw new IllegalArgumentException();
        int before=breakTime?rest:work;
        if(breakTime){
            rest=seconds;
            if(custom && seconds!=120)lastRest=seconds;
        }else{
            work=seconds;
            if(custom && seconds!=1200)lastWork=seconds;
        }
        if(before!=seconds && resting==breakTime){
            if(on)due=now+seconds*1000L;
            else if(left>0)left=seconds*1000L;
        }
    }
    boolean sound=true, vibrate=true, on, resting, alert;
    long due, left, serial, session;
    int seconds(){return resting?rest:work;}
    long remaining(long now){return on?Math.max(0,due-now):left>0?left:work*1000L;}
    void resume(long now){ if(!on){due=now+remaining(now);left=0;on=true;} }
    void pause(long now){ if(on){left=Math.max(1,due-now);on=false;alert=false;} }
    void stop(){session++;left=due=0;on=resting=alert=false;}
    boolean endSession(long expected){
        if(session!=expected || (!on && left==0))return false;
        stop();
        return true;
    }
    boolean advance(long now){
        if(!on || due>now)return false;
        long pair=1000L*(work+rest);
        due+=((now-due)/pair)*pair;
        do {resting=!resting;due+=seconds()*1000L;} while(due<=now);
        serial++;alert=true;
        return true;
    }
    static String time(long millis){
        long s=(millis+999)/1000;
        return String.format(Locale.ROOT,"%02d:%02d",s/60,s%60);
    }
    static String duration(int s){
        return (s>=60?s/60+" 分钟":"")+(s%60==0?"":(s>=60?" ":"")+s%60+" 秒");
    }
    String title(){if(serial<0)return "锁屏提醒测试";return resting?"已到休息时间！":"新一轮开始啦！";}
    String message(){if(serial<0)return sound?"测试铃声"+" · "+repeats+" 次":mode();return resting?"休息 "+duration(rest)+"，放松一下吧 ♡":"专注 "+duration(work)+"，继续加油吧！";}
    String mode(){return sound?(vibrate?"铃声 + 振动":"仅铃声"):(vibrate?"仅振动":"仅通知");}
}
