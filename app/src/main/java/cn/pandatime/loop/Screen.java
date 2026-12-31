package cn.pandatime.loop;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import static android.view.Gravity.*;

abstract class Screen extends Activity {
    static final int MINT=0xffedfcf7, INK=0xff182d3b, SUB=0xff43596a, GREEN=0xff007658, TEAL=0xff08ac83, PALE=0xffd9f7eb;
    final Handler handler=new Handler(Looper.getMainLooper());
    FrameLayout root,board;
    int w,h;
    float scale;
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().setDecorFitsSystemWindows(false);
        root=new FrameLayout(this);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{MINT,0xffd9f9ee,0xffc5f1e2}));
        board=new FrameLayout(this);
        root.addView(board,new FrameLayout.LayoutParams(-1,-1));
        root.setOnApplyWindowInsetsListener((v,i)->{
            Insets a=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            root.setPadding(a.left,a.top,a.right,a.bottom);return i;
        });
        board.addOnLayoutChangeListener((v,l,t,r,bottom,ol,ot,or,ob)->{
            int x=r-l,y=bottom-t;
            if(x<1||y<1||(w==x&&h==y))return;
            w=x;h=y;scale=Math.min(w/560f,h/1040f);
            board.post(()->{board.removeAllViews();render();});
        });
        setContentView(root);
    }
    abstract void render();
    int dp(float d){return Math.round(getResources().getDisplayMetrics().density*d);}
    int u(float d){return Math.round(scale*d);}
    <T extends View> T put(T v,int x,int y,int width,int height){
        FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(width,height);
        p.leftMargin=x;p.topMargin=y;board.addView(v,p);return v;
    }
    GradientDrawable bg(int col,int rad){
        GradientDrawable g=new GradientDrawable();g.setColor(col);g.setCornerRadius(rad);return g;
    }
    TextView text(String str,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(str);t.setTextColor(color);t.setGravity(CENTER);
        t.setTextSize(0,u(size));t.setIncludeFontPadding(false);t.setTypeface(Typeface.create("sans-serif",bold?Typeface.BOLD:Typeface.NORMAL));
        return t;
    }
    TextView label(String str,int size,int x,int y,int width,int height,int color,boolean bold){
        TextView t=text(str,size,color,bold);
        t.setSingleLine(true);t.setAutoSizeTextTypeUniformWithConfiguration(Math.max(1,u(size*.59f)),Math.max(2,u(size)),1,0);
        return put(t,x,y,width,height);
    }
    ImageView img(int res,int x,int y,int ww,int hh){
        ImageView v=new ImageView(this);v.setImageResource(res);v.setScaleType(ImageView.ScaleType.FIT_XY);
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);return put(v,x,y,ww,hh);
    }
    void tap(View v,String desc,Runnable run){
        v.setContentDescription(desc);v.setClickable(true);v.setFocusable(true);
        v.setForeground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x302aaf91),null,bg(Color.WHITE,u(45))));
        v.setOnClickListener(o->run.run());
    }
    void hint(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    void openAlert(long serial){
        startActivity(new Intent(this,Reminder.class).putExtra("serial",serial).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP));
    }
}
