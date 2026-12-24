package app.morphe.extension.newx.liquidglass;
import java.util.Arrays;

public final class GlassTests {
    static long pair(float a,float b) {
        return ((long)Float.floatToIntBits(a)<<32) | (Float.floatToIntBits(b)&0xffffffffL);
    }
    static float[] values(float pos, int count, boolean rtl, int ref, int gloss, boolean light) {
        return Optics.values(pair(420,128),pair(30,34),pair(360,60),1,light,count,pos,rtl,ref,gloss,80,1);
    }
    public static void main(String[] args) {
        for(int i=2;i<=12;i++) for(int j=0;j<=4*(i-1);j++) {
            float[] a=values(j/4f,i,false,90,92,false), b=values(j/4f,i,true,90,92,false);
            assert a.length==40;
            for(float f:a) assert Float.isFinite(f);
            assert a[20]>=30 && a[22]<=390 && a[20]<a[22] && a[25]==1;
            assert Math.abs(a[20]+b[22]-420)<0.001;
        }
        assert values(-1,5,false,0,0,false)[25]==0;
        assert values(2,5,false,0,92,false)[9]==0;
        assert Optics.values(0,0,0,1,false,0,0,false,0,0,0,1)==null;
        assert Optics.values(pair(56,56),0,pair(56,56),1,false,5,2,false,90,90,80,0)[25]==0;
        for(float[] item:new float[][]{
            values(1,5,false,90,92,false), values(1,5,false,0,92,false),
            values(1,5,false,90,0,false), values(1,5,false,90,92,true),
            values(2.5f,5,false,90,92,false), values(-1,5,false,90,92,false)
        }) System.out.println(Arrays.toString(item));
    }
}
