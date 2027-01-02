package cn.pandatime.loop;
public class CycleTest {
 public static void main(String[] args) {
    Cycle c=new Cycle();
    assert c.remaining(0)==1200000;
    assert c.rest==120 && c.work==1200;
    c.select(true,93,true,0);c.select(false,1350,true,0);
    c.select(true,120,false,0);c.select(false,1200,false,0);
    assert c.lastRest==93 && c.lastWork==1350;
    c.resume(10);c.select(true,150,true,88);assert c.due==1200010;
    c.select(false,50,true,100);assert c.due==50100;
    c.pause(110);c.select(false,1200,false,200);assert c.left==1200000;
    c.stop();assert c.lastWork==50 && c.lastRest==150;
    c.rest=300;
    c.resume(180);assert c.due==1200180;
    assert !c.advance(1200179);
    assert c.advance(1200180)&&c.resting&&c.due==1500180;
    c.alert=false;assert c.on&&c.resting;
    assert c.advance(1500180)&&!c.resting&&c.due==2700180;
    c.pause(1500181);assert c.left==1199999&&!c.on;
    c.resume(3000000);assert c.due==4199999;
    c.stop();assert !c.on&&!c.resting&&!c.alert&&c.left==0;
    c.work=8;c.rest=5;c.resume(0);
    for(long sec=0;sec<86400;sec++){
       boolean transition=c.advance(sec*1000);
       assert transition==(sec!=0&&(sec%13==0||sec%13==8));
       assert c.resting==(sec%13>=8);
       assert c.due>sec*1000L;
    }
    c.stop();c.resume(0);assert c.advance(130000008001L)&&c.resting&&c.due==130000013000L;
    assert Cycle.time(999).equals("00:01");assert Cycle.time(60001).equals("01:01");
    long previous=c.session;
    assert c.on && c.alert && c.resting;
    assert c.endSession(previous);
    assert !c.on && !c.alert && !c.resting && c.due==0 && c.left==0;
    assert c.work==8 && c.rest==5 && !c.advance(140000000000L);
    c.resume(100);
    assert !c.endSession(previous) && c.on;
    c.pause(200);
    assert c.endSession(c.session) && c.remaining(300)==8000;
    System.out.println("Cycle tests passed");
 }
}
