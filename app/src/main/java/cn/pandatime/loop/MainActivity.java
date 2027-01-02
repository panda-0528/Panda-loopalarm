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
    TextView digits,state,mode,reset;
    Artwork garden;
    ImageView resetIcon;
    final TimeTile[] tiles=new TimeTile[4];
    int theme=-1;
    static final int NAVY=0xff143b79, BLUE=0xff184d9b, ICE=0xffe3efff;
    void colors(){
        int current=s.resting?1:0;
        if(theme==current)return;
        theme=current;
        boolean rest=s.resting;
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,rest?
            new int[]{MINT,0xffd9f9ee,0xffc5f1e2}:new int[]{0xfff1f7ff,0xffe3eefe,0xffcedff9}));
        garden.blue=arc.blue=!rest;garden.invalidate();
        digits.setTextColor(rest?0xff0a5148:NAVY);state.setTextColor(rest?GREEN:BLUE);
        reset.setTextColor(rest?0xff0a5148:NAVY);
        resetIcon.setColorFilter(rest?GREEN:BLUE);
        reset.setBackground(bg(rest?PALE:ICE,u(46)));
    }
    Artwork arc; Control control;
    FrameLayout dial,drawer;
    View handle;
    float openness=0,downY,origin,dragDistance;
    boolean candidate,dragging;
    android.animation.ValueAnimator anim;
    Cycle s;
    boolean startRequested;
    Dialog sheet;
    MediaPlayer preview;
    final Runnable tick=new Runnable(){
        public void run(){
            s=Alarm.read(MainActivity.this);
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
        colors();
        for(TimeTile tile:tiles)tile.refresh();
        if(!s.mode().contentEquals(mode.getText()))mode.setText(s.mode());
    }
    @Override public void onResume(){
        super.onResume();s=Alarm.read(this);Alarm.changed=this::alert;
        handler.removeCallbacks(tick);tick.run();
        if(s.on)Alarm.countdown(this,s);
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
            if(!Alarm.timerEnabled(this))hint("倒计时通知已关闭，可在右上角设置中开启");
            else if(s.sound && muted())hint("系统闹钟音量为零，请调高后再试");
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
        theme=-1;int c=w/2,panel=h-u(550);
        garden=put(new Artwork(this,Artwork.GARDEN),0,0,w,h);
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
        drawer=put(new FrameLayout(this),0,panel,w,u(562));
        drawer.setClickable(true);drawer.setElevation(dp(7));
        GradientDrawable g=bg(0xffffffff,0);float r=u(50);
        g.setCornerRadii(new float[]{r,r,r,r,0,0,0,0});drawer.setBackground(g);
        board=drawer;
        dragDistance=u(550)-Math.min(u(50),dp(34));
        put(new View(this),c-u(34),u(20),u(68),u(7)).setBackground(bg(0xff93aaa8,u(4)));
        handle=put(new View(this),0,0,w,u(50));tap(handle,"展开设置",()->slide(openness<.5f));
        times(false,72);
        times(true,221);
        put(new View(this),c-u(245),u(362),u(490),dp(1)).setBackgroundColor(0xffe9f0f5);
        mode=row(u(366),R.drawable.bell,"提醒方式",this::audio);
        int y=u(462);
        reset=label("重置",26,c-u(245),y,u(490),u(73),INK,true);
        tap(reset,"停止循环并重置",this::stop);
        resetIcon=img(R.drawable.reset,c-u(55),y+u(21),u(31),u(31));
        reset.setPadding(u(39),0,0,0);
        board=host;position(openness);paint(System.currentTimeMillis());
    }
    void times(boolean rest,int y){
        int mid=w/2,color=rest?GREEN:BLUE;
        img(rest?R.drawable.moon:R.drawable.clock,mid-u(245),u(y-16),u(32),u(32)).setColorFilter(color);
        label(rest?"休息时间":"专注时间",25,mid-u(202),u(y-23),u(175),u(46),INK,true).setGravity(START|CENTER_VERTICAL);
        TextView custom=label("自定义  ›",20,mid+u(115),u(y-33),u(128),u(60),SUB,false);
        custom.setGravity(END|CENTER_VERTICAL);
        tap(custom,rest?"自定义休息时间":"自定义专注时间",()->duration(rest));
        for(int j=0;j<2;j++){
            TimeTile tile=new TimeTile(rest,j==1);
            tiles[(rest?2:0)+j]=put(tile,mid+u(j==0?-245:7),u(y+26),u(238),u(90));
            tap(tile,"选择时间",()->choose(rest,tile.value,false));
        }
    }
    void choose(boolean rest,int value,boolean custom){
        s=Alarm.read(this);
        s.select(rest,value,custom,System.currentTimeMillis());
        Alarm.update(this,s);paint(System.currentTimeMillis());
    }
    final class TimeTile extends View {
        final boolean rest,history;
        int value=-1;
        boolean selected;
        String duration;
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        final Rect bounds=new Rect();
        TimeTile(boolean rest,boolean history){super(MainActivity.this);this.rest=rest;this.history=history;}
        void refresh(){
            int next=history?(rest?s.lastRest:s.lastWork):(rest?120:1200);
            boolean active=(rest?s.rest:s.work)==next;
            if(next==value && active==selected)return;
            value=next;selected=active;setSelected(active);
            duration=next%60==0?Cycle.duration(next):Cycle.time(next*1000L);
            setContentDescription((rest?"休息":"专注")+(history?"上次自定义":"")+Cycle.duration(next));
            GradientDrawable g=bg(active?(rest?0xffd8f8ed:ICE):0xfff4f7fa,u(22));
            g.setStroke(Math.max(1,u(1.5f)),active?(rest?GREEN:BLUE):0xffe9eff3);
            setBackground(g);invalidate();
        }
        void centered(Canvas c,String text,float x,float y,float size,int color,boolean bold){
            paint.setStyle(Paint.Style.FILL);paint.setColor(color);paint.setTextSize(size);
            paint.setTypeface(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT);
            paint.getTextBounds(text,0,text.length(),bounds);
            c.drawText(text,x-bounds.exactCenterX(),y-bounds.exactCenterY(),paint);
        }
        @Override protected void onDraw(Canvas c){
            if(value<0)return;
            c.scale(getWidth()/153f,getHeight()/58f);
            int col=rest?GREEN:BLUE;
            centered(c,duration,76.5f,29,duration.length()>5?15:17,selected?col:INK,true);
            if(history){
                paint.setColor(0xffe2eaf1);c.drawRoundRect(117,4,148,19,7.5f,7.5f,paint);
                centered(c,"上次",132.5f,11.5f,9.5f,0xff51697b,false);
            }
            if(selected){
                paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(2.2f);paint.setColor(col);
                paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);
                Path tick=new Path();tick.moveTo(16,29);tick.lineTo(20,33);tick.lineTo(27,25);c.drawPath(tick,paint);
            }
        }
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
            p.setColor(s.resting?0x30259670:0x3023529e);c.drawCircle(0,4,36,p);
            p.setAlpha(255);p.setShader(new LinearGradient(-19,-36,12,36,s.resting?0xff12be8b:0xff326ac5,s.resting?0xff007c62:0xff133f89,Shader.TileMode.CLAMP));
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
    final class Adjuster extends LinearLayout {
        final EditText minutes,seconds;
        final int color,pale;
        final Runnable[] repeating=new Runnable[1];
        Adjuster(boolean rest,int total){
            super(MainActivity.this);
            color=rest?GREEN:BLUE;pale=rest?PALE:ICE;
            setOrientation(VERTICAL);
            LinearLayout fields=new LinearLayout(MainActivity.this);addView(fields,-1,-2);
            minutes=field(fields,"分钟",total/60,3,60);
            TextView colon=text(":",35,INK,true);colon.setTextSize(28);fields.addView(colon,dp(25),dp(150));
            seconds=field(fields,"秒",total%60,2,1);
            LinearLayout steps=new LinearLayout(MainActivity.this);addView(steps,-1,-2);
            step(steps,"− 5 分钟",-300);step(steps,"＋ 5 分钟",300);
        }
        EditText field(LinearLayout row,String unit,int initial,int length,int amount){
            LinearLayout col=new LinearLayout(MainActivity.this);col.setOrientation(VERTICAL);
            row.addView(col,new LinearLayout.LayoutParams(0,-2,1));
            step(col,"＋",amount);
            EditText e=new EditText(MainActivity.this);e.setSingleLine();e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
            e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(length)});
            e.setSelectAllOnFocus(true);e.setTextColor(color);e.setGravity(CENTER);e.setTextSize(32);e.setTypeface(Typeface.DEFAULT_BOLD);
            e.setBackgroundColor(Color.TRANSPARENT);e.setPadding(0,0,0,0);e.setContentDescription(unit);
            e.setText(format(initial));col.addView(e,-1,dp(52));
            TextView t=text(unit,21,SUB,false);t.setTextSize(13);col.addView(t,-1,dp(24));
            step(col,"−",-amount);return e;
        }
        void step(LinearLayout row,String str,int delta){
            TextView key=text(str,24,color,true);key.setTextSize(Math.abs(delta)==300?15:21);
            key.setBackground(bg(pale,dp(18)));
            LinearLayout.LayoutParams params=row.getOrientation()==HORIZONTAL?
                new LinearLayout.LayoutParams(0,dp(44),1):new LinearLayout.LayoutParams(-1,dp(44));
            params.setMargins(dp(4),dp(6),dp(4),dp(6));row.addView(key,params);
            tap(key,(delta>0?"增加":"减少")+Cycle.duration(Math.abs(delta)),()->change(delta));
            key.setOnLongClickListener(v->{
                stopRepeat();repeating[0]=new Runnable(){public void run(){
                    if(!key.isPressed() || !key.isAttachedToWindow())return;
                    change(delta);handler.postDelayed(this,110);
                }};repeating[0].run();return true;
            });
            key.setOnTouchListener((v,event)->{
                if(event.getActionMasked()==MotionEvent.ACTION_UP||event.getActionMasked()==MotionEvent.ACTION_CANCEL)stopRepeat();
                return false;
            });
        }
        void stopRepeat(){if(repeating[0]!=null)handler.removeCallbacks(repeating[0]);}
        @Override protected void onDetachedFromWindow(){stopRepeat();super.onDetachedFromWindow();}
        String format(int n){return String.format(java.util.Locale.ROOT,"%02d",n);}
        int number(EditText t){return t.length()==0?0:Integer.parseInt(t.getText().toString());}
        int value(){return number(minutes)*60+number(seconds);}
        void change(int delta){
            int n=Math.max(5,Math.min(10859,value()+delta));
            minutes.setText(format(n/60));seconds.setText(format(n%60));
        }
    }
    void duration(boolean rest){
        s=Alarm.read(this);
        LinearLayout l=sheet(rest?"自定义休息时间":"自定义专注时间");
        Adjuster adjust=new Adjuster(rest,rest?s.rest:s.work);
        l.addView(adjust,-1,-2);
        button(l,"确定",()->{
            if(adjust.number(adjust.seconds)>59){hint("秒数请填写 0 到 59");return;}
            int v=adjust.value();
            if(v<5 || v>10859){hint("时长范围为 5 秒至 180 分 59 秒");return;}
            choose(rest,v,true);sheet.dismiss();
        });
        TextView ok=(TextView)l.getChildAt(l.getChildCount()-1);
        ok.setBackground(bg(adjust.pale,dp(26)));ok.setTextColor(adjust.color);
        sheet.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    }
    static final int PANEL=0xfff1f5fa;
    int accent(){return s.resting?GREEN:BLUE;}
    int tint(){return s.resting?PALE:ICE;}
    LinearLayout panel(String title){
        LinearLayout l=sheet(title);
        Window win=sheet.getWindow();
        win.setGravity(BOTTOM|CENTER_HORIZONTAL);
        win.setLayout(Math.min(w,dp(480)),-2);
        ScrollView scroll=(ScrollView)l.getParent();
        GradientDrawable background=bg(Color.WHITE,0);
        float r=dp(30);
        background.setCornerRadii(new float[]{r,r,r,r,0,0,0,0});
        scroll.setBackground(background);scroll.setClipToOutline(true);
        l.removeAllViews();l.setPadding(dp(20),dp(14),dp(20),dp(24));
        View grip=new View(this);grip.setBackground(bg(0xffabbacb,dp(2)));
        LinearLayout.LayoutParams gripParams=new LinearLayout.LayoutParams(dp(44),dp(4));
        gripParams.gravity=CENTER_HORIZONTAL;gripParams.bottomMargin=dp(7);l.addView(grip,gripParams);
        LinearLayout header=row(l,64);
        TextView heading=cell(header,title,22,INK,true,0);
        heading.setGravity(START|CENTER_VERTICAL);
        tap(cell(header,"×",24,SUB,false,44),"关闭",sheet::dismiss);
        return l;
    }
    LinearLayout group(LinearLayout l){
        LinearLayout g=new LinearLayout(this);g.setOrientation(LinearLayout.VERTICAL);
        g.setBackground(bg(PANEL,dp(18)));l.addView(g,-1,-2);return g;
    }
    void gap(LinearLayout l,int height){l.addView(new View(this),-1,dp(height));}
    LinearLayout row(LinearLayout parent,int height){
        LinearLayout r=new LinearLayout(this);r.setGravity(CENTER_VERTICAL);
        r.setMinimumHeight(dp(height));parent.addView(r,-1,-2);return r;
    }
    TextView cell(LinearLayout parent,String name,int size,int color,boolean bold,int width){
        TextView t=text(name,25,color,bold);t.setTextSize(size);
        t.setMinHeight(dp(48));
        parent.addView(t,new LinearLayout.LayoutParams(dp(width),-2,width==0?1:0));return t;
    }
    void divider(LinearLayout l){
        View v=new View(this);v.setBackgroundColor(0xffdfe7ef);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(1));
        lp.setMargins(dp(16),0,dp(16),0);l.addView(v,lp);
    }
    void primary(LinearLayout l,String title,Runnable action){
        button(l,title,action);
        TextView b=(TextView)l.getChildAt(l.getChildCount()-1);
        b.setBackground(bg(accent(),dp(26)));b.setTextColor(Color.WHITE);
    }
    Switch option(LinearLayout g,String name,boolean checked){
        Switch sw=new Switch(this);sw.setText(name);sw.setTextSize(16);sw.setTextColor(INK);
        sw.setTypeface(Typeface.DEFAULT_BOLD);sw.setChecked(checked);
        sw.setPadding(dp(16),0,dp(16),0);sw.setSwitchMinWidth(dp(44));
        GradientDrawable track=bg(Color.WHITE,dp(12));track.setSize(dp(44),dp(24));
        GradientDrawable dot=bg(Color.WHITE,dp(10));dot.setSize(dp(18),dp(18));
        sw.setTrackDrawable(track);sw.setThumbDrawable(new InsetDrawable(dot,dp(3)));
        int[][] states={{android.R.attr.state_checked},{}};
        sw.setTrackTintList(new android.content.res.ColorStateList(states,new int[]{accent(),0xffa8b5c3}));
        sw.setThumbTintList(android.content.res.ColorStateList.valueOf(Color.WHITE));
        g.addView(sw,-1,dp(52));return sw;
    }
    void release(){if(preview!=null){preview.release();preview=null;}}
    void sample(int i){
        release();
        try{
            preview=MediaPlayer.create(this,Alarm.SOUNDS[i],Alarm.ATTR,0);
            if(preview!=null){preview.setOnCompletionListener(mp->{if(preview==mp)release();});preview.start();}
        }catch(Exception e){hint("无法试听，请检查闹钟音量");}
    }
    boolean muted(){return getSystemService(AudioManager.class).getStreamVolume(AudioManager.STREAM_ALARM)==0;}
    void audio(){
        s=Alarm.read(this);
        LinearLayout l=panel("提醒方式"),toggles=group(l);
        Switch sound=option(toggles,"铃声",s.sound);divider(toggles);
        Switch vibrate=option(toggles,"振动",s.vibrate);
        sound.setOnCheckedChangeListener((v,on)->{if(!on)release();});
        line(l,"提示音",15,SUB,true,52);
        int[] tone={s.tone},count={s.repeats};
        int color=accent(),light=tint();
        LinearLayout[] cards=new LinearLayout[Alarm.NAMES.length];
        TextView[] names=new TextView[cards.length],marks=new TextView[cards.length];
        Runnable refresh=()->{
            for(int i=0;i<cards.length;i++){
                boolean chosen=tone[0]==i;
                GradientDrawable box=bg(chosen?light:PANEL,dp(14));
                if(chosen)box.setStroke(dp(1),color);
                cards[i].setBackground(box);names[i].setSelected(chosen);
                names[i].setTextColor(chosen?color:INK);
                names[i].setTypeface(chosen?Typeface.DEFAULT_BOLD:Typeface.DEFAULT);
                marks[i].setText(chosen?"✓":"");
            }
        };
        for(int i=0;i<cards.length;i++){
            int n=i;if(i>0)gap(l,7);
            LinearLayout card=cards[i]=row(l,50);card.setPadding(dp(18),0,dp(5),0);
            names[i]=cell(card,Alarm.NAMES[i],16,INK,false,0);
            names[i].setGravity(START|CENTER_VERTICAL);
            marks[i]=cell(card,"",17,color,true,30);
            Runnable select=()->{tone[0]=n;sound.setChecked(true);refresh.run();};
            tap(names[i],Alarm.NAMES[i],select);
            card.setOnClickListener(v->select.run());
            TextView play=cell(card,"▶",13,color,true,48);
            GradientDrawable circle=bg(Color.WHITE,dp(15));
            play.setBackground(new InsetDrawable(circle,dp(10)));
            tap(play,"试听"+Alarm.NAMES[i],()->sample(n));
        }
        refresh.run();gap(l,16);
        LinearLayout steps=row(l,56);
        cell(steps,"播放次数",16,INK,true,0).setGravity(START|CENTER_VERTICAL);
        TextView minus=cell(steps,"−",21,color,true,48);
        TextView value=cell(steps,"",16,INK,true,60);
        TextView plus=cell(steps,"+",21,color,true,48);
        for(TextView t:new TextView[]{minus,plus})
            t.setBackground(new InsetDrawable(bg(light,dp(11)),dp(6)));
        Runnable update=()->{
            value.setText(count[0]+" 次");
            minus.setEnabled(count[0]>1);plus.setEnabled(count[0]<10);
            minus.setAlpha(minus.isEnabled()?1f:.45f);plus.setAlpha(plus.isEnabled()?1f:.45f);
        };
        tap(minus,"减少播放次数",()->{count[0]--;update.run();});
        tap(plus,"增加播放次数",()->{count[0]++;update.run();});update.run();
        primary(l,"保存",()->{
            s=Alarm.read(this);s.sound=sound.isChecked();s.vibrate=vibrate.isChecked();
            s.tone=tone[0];s.repeats=count[0];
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
    void setting(LinearLayout l,String name,Boolean enabled,Runnable run){
        if(l.getChildCount()>0)divider(l);
        LinearLayout r=row(l,55);r.setPadding(dp(16),0,dp(8),0);
        cell(r,name,16,INK,true,0).setGravity(START|CENTER_VERTICAL);
        String status=enabled==null?"":enabled?"已开启":"去开启";
        if(enabled!=null){
            TextView badge=cell(r,status,13,enabled?GREEN:BLUE,true,70);
            badge.setMinHeight(dp(28));badge.setBackground(bg(enabled?PALE:ICE,dp(14)));
        }
        cell(r,"›",22,SUB,false,32);tap(r,name+" "+status,run);
    }
    void xiaomi(){
        LinearLayout l=panel("小米后台设置");
        LinearLayout g=group(l);g.setPadding(dp(16),dp(12),dp(16),dp(12));
        line(g,"后台运行",16,INK,true,38);
        line(g,"允许自启动，将省电策略设为“无限制”。",15,SUB,false,0);
        gap(g,12);line(g,"锁屏与悬浮通知",16,INK,true,38);
        line(g,"允许锁屏显示、后台弹出界面和悬浮通知。",15,SUB,false,0);
        gap(g,12);line(g,"避免重复提示音",16,INK,true,38);
        line(g,"将“循环与锁屏提醒”的系统通知音设为无。",15,SUB,false,0);
        primary(l,"打开应用信息",()->launch(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName()))));
        sheet.setOnCancelListener(d->settings());
    }
    void settings(){
        s=Alarm.read(this);LinearLayout l=panel("锁屏与后台提醒"),permissions=group(l);
        setting(permissions,"应用通知",Alarm.notifications(this,s),()->launch(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName())));
        setting(permissions,"循环倒计时",Alarm.timerEnabled(this),()->launch(new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName()).putExtra(Settings.EXTRA_CHANNEL_ID,Alarm.TIMER_CHANNEL)));
        setting(permissions,"全屏提醒",Alarm.full(this),this::fullAccess);
        setting(permissions,"闹钟和提醒",Alarm.exact(this),()->launch(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName()))));
        gap(l,16);LinearLayout more=group(l);
        setting(more,"系统声音设置",null,()->launch(new Intent(Settings.ACTION_SOUND_SETTINGS)));
        setting(more,"小米后台设置",null,this::xiaomi);
        gap(l,42);
        primary(l,"10 秒后测试锁屏提醒",()->{
            s=Alarm.read(this);
            if(!Alarm.notifications(this,s)||!Alarm.exact(this)){hint("请先允许通知和闹钟权限");return;}
            if(s.on&&s.remaining(System.currentTimeMillis())<40000){hint("即将提醒，请在本次提醒结束后测试");return;}
            if(s.alert)Alarm.ack(this,s.serial);
            if(Alarm.test(this)){sheet.dismiss();hint("已安排测试，请在 10 秒内锁屏或切到其他应用");}
            else hint("请允许闹钟和提醒权限");
        });
    }
}
