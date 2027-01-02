package cn.pandatime.loop;
import android.content.Context;
import android.graphics.*;
import android.view.View;

final class Artwork extends View {
    static final int GARDEN=0,DIAL=1,STRETCH=2;
    static final int DARK=0xff203344, SOFT=0xff3d5364, MINT=0xff0da97c;
    final int kind;
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.DITHER_FLAG);
    final RectF rect=new RectF();
    Canvas c;
    float fraction=1;
    boolean blue;
    int tint(int color){
        if(!blue || Color.green(color)<=Color.red(color)+6 || Color.green(color)<Color.blue(color))return color;
        int r=Color.red(color),g=Color.green(color),b=Color.blue(color);
        return Color.argb(Color.alpha(color),Math.min(255,r+(g-r)/8),Math.min(255,(r+g*2)/3),Math.min(255,g+15));
    }
    Artwork(Context ctx,int type){super(ctx);kind=type;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
    void fill(int col){p.setStyle(Paint.Style.FILL);p.setColor(tint(col));p.setShader(null);}
    void pen(int col,float width){fill(col);p.setStrokeWidth(width);p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);}
    void grad(float y,float end,int a,int b){fill(a);p.setShader(new LinearGradient(0,y,0,end,tint(a),tint(b),Shader.TileMode.CLAMP));}
    void oval(float x,float y,float a,float b){c.drawOval(x-a,y-b,x+a,y+b,p);}
    void oval(float x,float y,float a,float b,int col){fill(col);oval(x,y,a,b);}
    void line(float x,float y,float a,float b){c.drawLine(x,y,a,b,p);}
    void path(float x,float y,float... points){
        Path v=new Path();v.moveTo(x,y);
        for(int i=0;i<points.length;i+=6)v.cubicTo(points[i],points[i+1],points[i+2],points[i+3],points[i+4],points[i+5]);
        c.drawPath(v,p);
    }
    void leaf(float x,float y,float angle,float len,int base,int tip){
        c.save();c.translate(x,y);c.rotate(angle);c.scale(len/60,len/60);
        grad(0,-60,base,tip);
        path(0,0,-12,-15,-9,-41,6,-60,12,-30,10,-16,0,0);
        pen(0x42ffffff,1.3f);path(0,-3,1,-17,1,-27,4,-43);c.restore();
    }
    void sprig(float x,float y,float a,float size){
        c.save();c.translate(x,y);c.rotate(a);c.scale(size,size);
        pen(0xff34bd8e,5);path(0,0,0,-15,2,-31,-2,-44);
        leaf(0,-23,41,43,0xff16a879,0xff73e0a9);
        leaf(0,-15,-51,45,0xff159772,0xff8ae4a7);
        leaf(0,-34,-16,41,0xff19b07f,0xff7be5b0);c.restore();
    }
    void garden(){
        float height=getHeight()*560f/getWidth();c.scale(getWidth()/560f,getWidth()/560f);
        for(int i=0;i<2;i++){
            c.save();if(i==1){c.translate(560,0);c.scale(-1,1);}
            float y=height*(i==0?.34f:.50f);
            pen(0x5355cda0,7);path(-18,y+97,-4,y+43,31,y-6,32,y-93);
            leaf(30,y-47,32,104,0x5545c690,0x335ed6a4);
            leaf(31,y-62,-14,73,0x6646cd9d,0x2045c690);
            leaf(18,y-6,58,72,0x5561d9a8,0x204bd498);
            leaf(4,y+23,-16,79,0x6444c796,0x2269e3ae);
            float base=height+(i==0?38:4);
            pen(0x8069d8b0,9);path(-7,base+2,30,base-73,52,base-151,47,base-227);
            for(int j=0;j<3;j++){
                float ly=base-98-j*54;
                leaf(29+j*9,ly,60-j*9,112-j*12,0x991bb586,0x4779e4b7);
                leaf(29+j*9,ly,-31-j*7,87,0x8c21bc8d,0x3640c99a);
            }
            leaf(67,base-32,53,124,0x552fc698,0x3f4fd39b);
            c.restore();
        }
        oval(121,height*.165f,5,5,0x9047c997);oval(456,height*.695f,5,5,0x90ffffff);
    }
    void ear(float x,float y){
        grad(y-23,y+24,SOFT,DARK);oval(x,y,25,25);
        oval(x,y+3,14,14,0xff506575);
    }
    void face(boolean nap){
        ear(-54,-35);ear(54,-35);
        grad(-48,58,0xffffffff,0xfff0f8fc);oval(0,2,76,59);
        pen(DARK,3.8f);oval(0,2,76,59);
        for(int side:new int[]{-1,1}){
            c.save();c.scale(side,1);
            oval(46,17,12,6.5f,0xffffb3ac);
            c.save();c.translate(28,0);c.rotate(-38);grad(-16,16,SOFT,0xff203142);oval(0,0,12,16);c.restore();
            if(nap){
                pen(0xff101f2a,2.7f);path(21,0,26,5,30,5,35,0);
            }else{
                oval(26,-.5f,6,7,0xff12242f);oval(24,-3,3,3,Color.WHITE);oval(29,2.5f,1.4f,1.4f,Color.WHITE);
            }
            c.restore();
        }
        fill(DARK);path(-6,6,-5,2,5,2,6,6,6,11,0,13,0,13,0,13,-6,11,-6,6);
        pen(DARK,2.5f);line(0,11,0,15);path(-8,15,-5,20,-1,18,0,15,2,18,6,20,8,15);
    }
    void glint(float x,float y,int col){
        pen(col,4.5f);line(x,y,x+4,y-15);line(x+13,y+6,x+25,y-6);line(x+19,y+18,x+33,y+15);
    }
    void dial(){
        c.scale(getWidth()/560f,getHeight()/600f);
        c.save();c.translate(280,140);c.rotate(-5);face(false);c.restore();
        glint(354,61,0xff257c68);
        oval(280,363,180,180,0x16359e83);
        grad(181,535,0xffffffff,0xfff5fffb);oval(280,350,175,175);
        sprig(142,247,-41,.83f);sprig(448,323,57,.83f);
        rect.set(109,179,451,521);
        pen(0xffb3e8d6,23);c.drawOval(rect,p);
        float start=360*(1-Math.max(0,Math.min(fraction,1)));
        pen(0xff00a678,22);
        p.setShader(new LinearGradient(80,140,485,560,blue?new int[]{0xff164186,0xff376dc5,0xff153f8b}:new int[]{0xff069d70,0xff35ce90,0xff00a98b},null,Shader.TileMode.CLAMP));
        c.drawArc(rect,-90+start,360-start,false,p);
        pen(0x88beffda,4);c.drawArc(104,174,456,526,-90+start,360-start,false,p);
        for(int i=0;i<12;i++){
            c.save();c.rotate(i*30,280,350);
            pen(0x2a116f57,4.2f);line(280,169,280,189);
            pen(0x83deffed,2.3f);line(283,170,283,189);c.restore();
        }
        if(start>1){
            c.save();c.rotate(start,280,350);
            oval(280,179,10,10,0xffffffff);oval(280,179,6.5f,6.5f,0xff007958);c.restore();
        }
        for(int sign:new int[]{-1,1}){
            c.save();c.translate(280+sign*75,190-sign*3);c.rotate(sign*20);
            oval(0,4,24,16,0x26112f3b);
            grad(-16,16,SOFT,DARK);oval(0,0,24,16);c.restore();
        }
    }
    void stretch(){
        c.scale(getWidth()/560f,getHeight()/389f);
        grad(292,389,0x706ed9b4,0x0044c693);oval(280,420,368,124);
        oval(299,330,113,16,0x493bb991);
        sprig(100,311,-14,.68f);sprig(447,269,15,1);sprig(480,327,26,.55f);
        grad(225,336,SOFT,DARK);
        c.drawRoundRect(244,260,298,334,17,17,p);c.drawRoundRect(345,252,401,334,18,18,p);
        oval(274,323,35,12,DARK);oval(381,323,32,12,DARK);
        c.save();c.translate(302,214);c.rotate(-31);
        grad(-106,94,SOFT,DARK);oval(0,0,89,101);
        oval(65,-37,25,75,DARK);
        c.save();c.translate(-90,-19);c.rotate(64);grad(-61,61,SOFT,DARK);oval(0,0,22,59);c.restore();
        grad(-12,93,0xffffffff,0xffe6f4f6);oval(0,36,79,51);
        c.translate(-11,-86);c.scale(1.09f,1.09f);face(true);c.restore();
        glint(314,63,blue?0xff3256a1:0xff129970);
    }
    static Bitmap mascot(Context ctx,boolean rest){
        Artwork a=new Artwork(ctx,rest?STRETCH:DIAL);
        Bitmap bm=Bitmap.createBitmap(280,220,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(bm);
        a.c=canvas;
        if(rest){
            a.layout(0,0,560,389);
            canvas.scale(.66f,.66f);canvas.translate(-76,-11);a.stretch();
        }else{
            canvas.translate(132,132);canvas.scale(1.36f,1.36f);
            a.sprig(-74,46,-54,.55f);a.sprig(79,48,57,.6f);
            canvas.save();canvas.clipRect(-100,-100,100,46);a.face(false);canvas.restore();a.glint(57,-54,0xff184d9b);
            a.pen(0xff2356a4,6);a.line(-90,46,92,46);
            a.oval(-64,44,20,14,DARK);a.oval(64,44,20,14,DARK);
        }
        a.c=null;return bm;
    }
    @Override protected void onDraw(Canvas canvas){
        c=canvas;c.save();
        if(kind==GARDEN)garden();else if(kind==STRETCH)stretch();else dial();
        c.restore();c=null;
    }
}
