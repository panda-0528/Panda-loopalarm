package cn.pandatime.loop;
import android.*;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.*;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import static android.view.Gravity.*;

public final class MainActivity extends Screen {
    TextView digits,state,time1,time2,mode,reset;
    Artwork arc; Control control;
    FrameLayout dial,drawer;
    View handle;
    float openness=0,downY,origin,dragDistance;
    boolean candidate,dragging;
    android.animation.ValueAnimator anim;
    int previewLevel=100;
    Cycle s;
    boolean startRequested;
    Dialog sheet;
    MediaPlayer preview;
    final Runnable tick=new Runnable(){
        public void run(){
            long now=System.currentTimeMillis();
            if(s.on&&now>=s.due){Alarm.check(MainActivity.this,false);s=Alarm.read(MainActivity.this);}
            paint(now);
            handler.postDelayed(this,250);
        }
    };
    void alert(){
        Cycle a=Alarm.live(this);
        if(sheet!=null)sheet.dismiss();
        if(a.alert)openAlert(a.serial);
    }
    void paint(long now){
        if(digits==null)return;
        long ms=s.remaining(now);
        String t=Cycle.time(ms);
        if(!t.contentEquals(digits.getText()))digits.setText(t);
        String stage=(s.resting?"休息":"专注")+(s.on?"中":s.left>0?"已暂停":"");
        if(!stage.contentEquals(state.getText()))state.setText(stage);
        arc.fraction=ms/(s.seconds()*1000f);arc.invalidate();
        control.active=s.on;control.invalidate();
        control.setContentDescription(s.on?"暂停":s.left>0?"继续":"开始");
        time1.setText(Cycle.duration(s.work));time2.setText(Cycle.duration(s.rest));mode.setText(s.mode());
    }
    @Override public void onResume(){
        super.onResume();s=Alarm.read(this);Alarm.changed=this::alert;
        handler.removeCallbacks(tick);tick.run();
    }
    @Override public void onPause(){
        Alarm.changed=null;handler.removeCallbacks(tick);release();super.onPause();
    }
    @Override public void onDestroy(){if(sheet!=null)sheet.dismiss();super.onDestroy();}
    void toggle(){
        s=Alarm.read(this);
        if(s.on){s.pause(System.currentTimeMillis());}
        else {
            if(checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){
                if(shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)){
                    hint("请先允许通知，才能在后台提醒");settings();return;
                }
                startRequested=true;
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},12);return;
            }
            if(!Alarm.notifications(this,s)||!Alarm.exact(this)){hint("请先开启通知和闹钟权限");settings();return;}
            if(s.sound && muted())hint("系统闹钟音量为零，请调高后再试");
            s.resume(System.currentTimeMillis());
        }
        Alarm.update(this,s);paint(System.currentTimeMillis());
        if(s.on&&!Alarm.full(this)&&!Alarm.prefs(this).getBoolean("asked",false)){
            Alarm.prefs(this).edit().putBoolean("asked",true).apply();
            new AlertDialog.Builder(this).setTitle("已开始计时").setMessage("要在锁屏时看到熊猫提醒，请允许全屏通知。也可以稍后点右上角齿轮设置。")
            .setPositiveButton("去设置",(d,i)->fullAccess()).setNegativeButton("稍后",null).show();
        }
    }
    @Override public void onRequestPermissionsResult(int code,String[] p,int[] results){
        super.onRequestPermissionsResult(code,p,results);
        if(code==12){
            boolean resume=startRequested;startRequested=false;
            if(results.length>0&&results[0]==0){if(resume)toggle();}
            else{hint("计时尚未开始，请在通知设置里允许提醒");settings();}
        }
    }
    void stop(){
        Alarm.cancelTest(this);s=Alarm.read(this);s.stop();Alarm.update(this,s);paint(System.currentTimeMillis());
        slide(false);hint("已停止循环并重置");
    }
    void position(float x){
        openness=Math.min(1,Math.max(0,x));
        if(drawer==null)return;
        drawer.setTranslationY((1-openness)*dragDistance);
        float zoom=1.23f-.23f*openness;
        dial.setScaleX(zoom);dial.setScaleY(zoom);
        dial.setTranslationY((1-openness)*(h-u(640))*.39f);
        handle.setContentDescription(openness>.5f?"收起设置":"上拉展开设置");
    }
    void slide(boolean open){
        if(anim!=null)anim.cancel();
        anim=android.animation.ValueAnimator.ofFloat(openness,open?1:0);
        anim.setInterpolator(new android.view.animation.DecelerateInterpolator(1.7f));anim.setDuration(270);
        anim.addUpdateListener(a->position((float)a.getAnimatedValue()));anim.start();
    }
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        if(drawer==null)return super.dispatchTouchEvent(e);
        int action=e.getActionMasked();
        float y=e.getY()-root.getPaddingTop();
        if(action==MotionEvent.ACTION_DOWN){
            downY=y;origin=openness;dragging=false;
            candidate=y>=drawer.getY()-dp(20);
        }else if(candidate && action==MotionEvent.ACTION_MOVE){
            if(!dragging&&Math.abs(y-downY)>ViewConfiguration.get(this).getScaledTouchSlop()){
                dragging=true;
                if(anim!=null)anim.cancel();
                MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(cancel);cancel.recycle();
            }
            if(dragging){position(origin+(downY-y)/dragDistance);return true;}
        }else if(action==MotionEvent.ACTION_UP || action==MotionEvent.ACTION_CANCEL){
            candidate=false;
            if(dragging){
                dragging=false;
                float dy=downY-y;
                slide(action==MotionEvent.ACTION_CANCEL?origin>.5f:Math.abs(dy)>dp(26)?dy>0:openness>.5f);
                return true;
            }
        }
        return super.dispatchTouchEvent(e);
    }
    @Override void render(){
        s=Alarm.read(this);
        if(anim!=null)anim.cancel();
        int c=w/2,panel=h-u(484);
        put(new Artwork(this,Artwork.GARDEN),0,0,w,h);
        board.setOnClickListener(v->{if(openness>.1f)slide(false);});
        dial=put(new FrameLayout(this),c-u(280),Math.round((panel-u(600))*.55f),u(560),u(600));
        FrameLayout host=board;board=dial;
        int cx=u(280),cy=u(350);
        arc=put(new Artwork(this,Artwork.DIAL),0,0,u(560),u(600));
        state=label("",23,cx-u(105),cy-u(102),u(210),u(38),GREEN,true);
        digits=label("20:00",85,cx-u(142),cy-u(65),u(284),u(110),INK,true);
        digits.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));
        digits.setLetterSpacing(-.022f);
        control=put(new Control(),cx-u(43),cy+u(49),u(86),u(86));tap(control,"开始",this::toggle);
        board=host;
        ImageView gear=img(R.drawable.gear,w-u(102),u(4),u(82),u(82));gear.setPadding(u(20),u(20),u(20),u(20));
        gear.setImportantForAccessibility(1);tap(gear,"设置与锁屏提醒",this::settings);
        drawer=put(new FrameLayout(this),0,panel,w,u(510));
        drawer.setClickable(true);drawer.setElevation(dp(7));
        GradientDrawable g=bg(0xffffffff,0);float r=u(50);
        g.setCornerRadii(new float[]{r,r,r,r,0,0,0,0});drawer.setBackground(g);
        board=drawer;
        dragDistance=u(484)-Math.max(u(75),dp(48));
        put(new View(this),c-u(34),u(26),u(68),u(7)).setBackground(bg(0xff93aaa8,u(4)));
        handle=put(new View(this),0,0,w,u(62));tap(handle,"展开设置",()->slide(openness<.5f));
        time1=row(u(56),R.drawable.clock,"循环间隔",()->duration(false));
        time2=row(u(149),R.drawable.moon,"休息时长",()->duration(true));
        mode=row(u(242),R.drawable.bell,"提醒方式",this::audio);
        int y=u(354);
        reset=label("   重置",30,c-u(240),y,u(480),u(92),INK,true);
        reset.setBackground(bg(PALE,u(47)));tap(reset,"停止循环并重置",this::stop);
        img(R.drawable.reset,c-u(63),y+u(26),u(39),u(39));
        reset.setPadding(u(24),0,0,0);
        board=host;position(openness);paint(System.currentTimeMillis());
    }
    TextView row(int y,int res,String name,Runnable action){
        int c=w/2;
        img(res,c-u(235),y+u(26),u(41),u(41));
        label(name,27,c-u(169),y,u(144),u(93),INK,true).setGravity(START|CENTER_VERTICAL);
        TextView t=label("",27,c-u(16),y,u(201),u(93),SUB,false);
        t.setGravity(END|CENTER_VERTICAL);
        label("›",48,c+u(205),y-u(3),u(42),u(93),0xffa5aaaf,false);
        View hit=put(new View(this),c-u(254),y,u(508),u(93));
        tap(hit,name,action);return t;
    }
    final class Control extends View {
        Paint p=new Paint(3);boolean active;
        Control(){super(MainActivity.this);}
        protected void onDraw(Canvas c){
            c.translate(getWidth()/2f,getHeight()/2f);c.scale(scale,scale);
            p.setColor(0x30259670);c.drawCircle(0,4,36,p);
            p.setAlpha(255);p.setShader(new LinearGradient(-19,-36,12,36,0xff12be8b,0xff007c62,Shader.TileMode.CLAMP));
            c.drawCircle(0,0,36,p);p.setShader(null);p.setColor(Color.WHITE);
            if(active){
                c.drawRoundRect(-11,-13,-4,13,4,4,p);c.drawRoundRect(4,-13,11,13,4,4,p);
            }else{
                Path path=new Path();path.moveTo(-8,-14);path.lineTo(14,0);path.lineTo(-8,14);path.close();
                p.setStyle(Paint.Style.FILL_AND_STROKE);p.setStrokeWidth(4);p.setStrokeJoin(Paint.Join.ROUND);c.drawPath(path,p);p.setStyle(Paint.Style.FILL);
            }
        }
    }
    LinearLayout sheet(String title){
        if(sheet!=null)sheet.dismiss();
        sheet=new Dialog(this);
        sheet.requestWindowFeature(Window.FEATURE_NO_TITLE);
        ScrollView scroll=new ScrollView(this);
        scroll.setBackground(bg(Color.WHITE,dp(26)));
        LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(dp(22),dp(20),dp(22),dp(22));
        scroll.addView(l);line(l,title,22,INK,true,46);
        sheet.setContentView(scroll);
        Window win=sheet.getWindow();
        win.setBackgroundDrawable(new ColorDrawable(0));win.setDimAmount(.23f);
        sheet.setCanceledOnTouchOutside(true);
        sheet.setOnDismissListener(d->release());
        sheet.show();
        win.setLayout(Math.min(w-dp(26),dp(415)),-2);
        return l;
    }
    TextView line(LinearLayout l,String str,float size,int color,boolean bold,int height){
        TextView t=text(str,25,color,bold);t.setTextSize(size);t.setSingleLine(false);
        t.setGravity(START|CENTER_VERTICAL);l.addView(t,-1,height==0?-2:dp(height));return t;
    }
    void button(LinearLayout l,String str,Runnable action){
        TextView t=line(l,str,17,0xff08624f,true,52);t.setGravity(CENTER);t.setBackground(bg(PALE,dp(27)));
        ((LinearLayout.LayoutParams)t.getLayoutParams()).topMargin=dp(16);tap(t,str,action);
    }
    NumberPicker picker(LinearLayout row,int val,int max,String suffix){
        NumberPicker n=new NumberPicker(this);n.setMinValue(0);n.setMaxValue(max);n.setValue(val);
        n.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);n.setWrapSelectorWheel(true);
        n.setTextSize(dp(21));n.setTextColor(INK);
        row.addView(n,new LinearLayout.LayoutParams(0,dp(154),1f));
        TextView unit=text(suffix,26,SUB,false);row.addView(unit,dp(30),-1);return n;
    }
    void duration(boolean rest){
        s=Alarm.read(this);int total=rest?s.rest:s.work;
        LinearLayout l=sheet(rest?"休息时长":"循环间隔");
        line(l,rest?"休息结束后自动开始下一轮。":"每轮专注的时间，不含休息。",14,SUB,false,36);
        LinearLayout row=new LinearLayout(this);l.addView(row,-1,-2);
        NumberPicker m=picker(row,total/60,180,"分"),sec=picker(row,total%60,59,"秒");
        line(l,"最短 5 秒。修改当前阶段会从新时长开始计时。",13,SUB,false,0);
        button(l,"确定",()->{
            int v=m.getValue()*60+sec.getValue();
            if(v<5){hint("请至少设置 5 秒");return;}
            s=Alarm.read(this);int before=rest?s.rest:s.work;
            if(rest)s.rest=v;else s.work=v;
            if(before!=v&&rest==s.resting){
                if(s.on)s.due=System.currentTimeMillis()+v*1000L;
                else if(s.left>0)s.left=v*1000L;
            }
            Alarm.update(this,s);paint(System.currentTimeMillis());sheet.dismiss();
        });
    }
    Switch option(LinearLayout l,String name,boolean checked){
        Switch sw=new Switch(this);sw.setText(name);sw.setTextSize(17);sw.setTextColor(INK);sw.setChecked(checked);
        l.addView(sw,-1,dp(54));return sw;
    }
    void release(){if(preview!=null){preview.release();preview=null;}}
    void sample(int i){
        release();
        try{
            preview=MediaPlayer.create(this,Alarm.SOUNDS[i],Alarm.ATTR,0);
            if(preview!=null){float v=previewLevel/100f;preview.setVolume(v,v);preview.setOnCompletionListener(mp->{if(preview==mp)release();});preview.start();}
        }catch(Exception e){hint("无法试听，请检查闹钟音量");}
    }
    boolean muted(){return getSystemService(AudioManager.class).getStreamVolume(AudioManager.STREAM_ALARM)==0;}
    void audio(){
        s=Alarm.read(this);LinearLayout l=sheet("提醒方式");
        Switch sound=option(l,"铃声",s.sound),vibrate=option(l,"振动",s.vibrate);
        previewLevel=s.volume;line(l,"轻点试听 · 每段开始时播放",14,SUB,false,34);
        RadioGroup group=new RadioGroup(this);l.addView(group,-1,-2);
        for(int i=0;i<3;i++){
            int id=i;
            RadioButton b=new RadioButton(this);b.setText("  "+Alarm.NAMES[i]);b.setTextSize(16);b.setTextColor(INK);
            b.setId(100+i);group.addView(b,-1,dp(48));
            b.setOnClickListener(v->{sound.setChecked(true);sample(id);});
        }
        group.check(100+s.tone);
        TextView repeats=line(l,"播放次数    "+s.repeats+" 次",16,INK,true,38);
        SeekBar count=new SeekBar(this);count.setMin(1);count.setMax(10);count.setProgress(s.repeats);
        l.addView(count,-1,dp(38));
        TextView level=line(l,"铃声音量    "+s.volume+"%",16,INK,true,38);
        SeekBar volume=new SeekBar(this);volume.setMin(1);volume.setMax(100);volume.setProgress(s.volume);
        l.addView(volume,-1,dp(38));
        SeekBar.OnSeekBarChangeListener change=new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar bar,int value,boolean user){
                if(bar==count)repeats.setText("播放次数    "+value+" 次");
                else {previewLevel=value;level.setText("铃声音量    "+value+"%");}
            }
            public void onStartTrackingTouch(SeekBar bar){}
            public void onStopTrackingTouch(SeekBar bar){if(bar==volume && sound.isChecked())sample(group.getCheckedRadioButtonId()-100);}
        };
        count.setOnSeekBarChangeListener(change);volume.setOnSeekBarChangeListener(change);
        count.setContentDescription("播放次数");volume.setContentDescription("铃声音量");
        line(l,muted()?"系统闹钟音量为零，请先调高。":"音量受系统闹钟音量限制。点“知道了”会停止本次播放。",13,muted()?0xffaf4925:SUB,false,0);
        button(l,"保存",()->{
            s=Alarm.read(this);s.sound=sound.isChecked();s.vibrate=vibrate.isChecked();s.tone=group.getCheckedRadioButtonId()-100;s.repeats=count.getProgress();s.volume=volume.getProgress();
            Alarm.save(this,s);paint(System.currentTimeMillis());sheet.dismiss();
        });
    }
    void launch(Intent i){
        if(sheet!=null)sheet.dismiss();
        try{startActivity(i);}
        catch(Exception ex){
            try{startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}
            catch(Exception ignored){hint("请到系统设置中找到熊猫循环钟");}
        }
    }
    void fullAccess(){
        if(Build.VERSION.SDK_INT>=34)launch(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,Uri.parse("package:"+getPackageName())));
        else launch(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName()));
    }
    void setting(LinearLayout l,String name,boolean enabled,Runnable run){
        TextView t=line(l,name+(enabled?"    已开启   ›":"    去开启   ›"),16,enabled?GREEN:INK,true,50);
        tap(t,t.getText().toString(),run);
    }
    void settings(){
        s=Alarm.read(this);LinearLayout l=sheet("锁屏与后台提醒");
        setting(l,"应用通知",Alarm.notifications(this,s),()->launch(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName())));
        setting(l,"全屏提醒",Alarm.full(this),this::fullAccess);
        setting(l,"闹钟和提醒",Alarm.exact(this),()->launch(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName()))));
        if(muted())line(l,"系统闹钟音量为零，请调高后测试。",14,0xffaf4925,true,0);
        TextView tone=line(l,"系统声音设置   ›",16,GREEN,true,43);
        tap(tone,"打开系统声音设置",()->launch(new Intent(Settings.ACTION_SOUND_SETTINGS)));
        button(l,"10 秒后测试锁屏提醒",()->{
            s=Alarm.read(this);
            if(!Alarm.notifications(this,s)||!Alarm.exact(this)){hint("请先允许通知和闹钟权限");return;}
            if(s.on&&s.remaining(System.currentTimeMillis())<40000){hint("即将提醒，请在本次提醒结束后测试");return;}
            if(s.alert)Alarm.ack(this,s.serial);
            if(Alarm.test(this)){sheet.dismiss();hint("已安排测试，请在 10 秒内锁屏或切到其他应用");}
            else hint("请允许闹钟和提醒权限");
        });
        line(l,"小米手机建议",17,INK,true,45);
        line(l,"在应用信息里允许自启动，将省电策略设为“无限制”。如有锁屏显示、后台弹出界面、悬浮通知选项，也请开启。\n\n请将“循环与锁屏提醒”的通知音保持为无，避免系统音叠加。勿扰模式可能影响闹钟。",14,SUB,false,0);
        TextView t=line(l,"打开应用信息   ›",16,GREEN,true,50);tap(t,"打开应用信息",()->launch(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName()))));
        button(l,"完成",()->sheet.dismiss());
    }
}
