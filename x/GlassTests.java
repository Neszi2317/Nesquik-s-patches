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
        assert Optics.lift(1,0,0)==0 && Optics.lift(1.0393f,0,0)>.99f;
        assert Optics.lift(1,1,0)==1 && Optics.lift(1,0,1)>.6f;
        assert Optics.lift(Float.NaN,0,0)==0;
        for(int count=2;count<=12;count++) for(int tab=0;tab<count;tab++) {
            for(boolean rtl:new boolean[]{false,true}) {
                float[] base=values(tab,count,rtl,90,92,false);
                assert Optics.droplet(base,0,85,90)==null;
                assert Optics.droplet(base,1,85,0)==null;
                float[] lens=Optics.droplet(base,1,85,90);
                for(float f:lens) assert Float.isFinite(f);
                assert lens[2]>=30 && lens[2]+lens[4]<=390.001f;
                assert lens[3]>=34 && lens[3]+lens[5]<=94.001f;
                assert lens[39]==1 && lens[34]==1 && lens[25]==0 && base[25]==0;
                assert lens[4]>0 && lens[5]>0 && lens[38]>0;
            }
        }
        for(float[] item:new float[][]{
            values(1,5,false,90,92,false), values(1,5,false,0,92,false),
            values(1,5,false,90,0,false), values(1,5,false,90,92,true),
            values(2.5f,5,false,90,92,false), values(-1,5,false,90,92,false)
        }) System.out.println(Arrays.toString(item));
        for(int chroma:new int[]{85,0}) for(float pressure:new float[]{.35f,1f}) {
            float[] base=values(1,5,false,90,92,false);
            float[] lens=Optics.droplet(base,pressure,chroma,90);
            System.out.println(Arrays.toString(base));
            System.out.println(Arrays.toString(lens));
        }
    }
}
