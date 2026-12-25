import java.util.Locale;
public class MotionTest {
    public static void main(String[] args) {
        for(int hz:new int[]{60,90,120})for(int[] preset:NesOptions.PRESETS){
            NesMotion m=new NesMotion();
            m.select(60,true);m.select(530,false);m.pressed=true;
            int k=0;
            while(m.advance(1f/hz,preset[7]*.01f,preset[8]*.01f))assert ++k<hz*2;
            assert m.x==530&&m.lift==1;
            m.dragBetween(200,100,500); assert m.x==200;
            m.dragBetween(310,100,500); assert m.x==310;
            m.dragBetween(-10,100,500); assert m.x==100;
            m.pressed=m.dragging=false;
            k=0;
            while(m.advance(1f/hz,preset[7]*.01f,preset[8]*.01f))assert ++k<hz*2;
            assert m.lift==0&&m.x==100;
        }
        // Trace used by the independent Skia visual fixture, 60 frames/second.
        NesMotion m=new NesMotion();m.select(90,true);
        for(int i=0;i<360;i++){
            if(i==21){m.pressed=true;m.select(450,false);}
            if(i==35)m.pressed=false;
            if(i==92)m.pressed=true;
            if(i>=118&&i<230)m.dragBetween(270+180*(float)Math.cos((i-118)*Math.PI*1.52/112),90,450);
            if(i==230){m.dragging=m.pressed=false;m.select(270,false);}
            if(i==271){m.pressed=true;m.select(90,false);}
            if(i==288)m.pressed=false;
            m.advance(1f/60,.90f,1);
            System.out.printf(Locale.ROOT,"%d %.4f %.4f %.4f%n",i,m.x,m.lift,m.velocity);
        }
    }
}
