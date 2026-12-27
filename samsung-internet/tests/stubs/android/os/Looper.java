package android.os;
public class Looper {
    static final Looper main=new Looper();
    public static Looper myLooper(){return Boolean.getBoolean("mainThread")?main:null;}
    public static Looper getMainLooper(){return main;}
}
