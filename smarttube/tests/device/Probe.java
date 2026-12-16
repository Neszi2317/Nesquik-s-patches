package fr.nesquik.tv.test;

import android.app.*;
import android.graphics.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.util.Log;
import java.io.*;
import java.lang.reflect.*;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.PlaybackFragment;

/** Isolated instrumentation. Uses SmartTube's own DEX, controller, ExoPlayer and injected methods. */
public class Probe extends Instrumentation {
    static Probe probe;
    static String base="com.liskovsoft.smartyoutubetv2.";
    static String exo="com.google.android.exoplayer2.";
    static String id="A1234567890";
    static Class<?> cls(String type) throws Exception { return Class.forName(type); }
    static Field field(String name) throws Exception {
        Field f=PlaybackFragment.class.getDeclaredField(name); f.setAccessible(true); return f;
    }
    static void log(String msg) { Log.i("SegmentProbe",msg); }
    public void onCreate(Bundle b) { super.onCreate(b); probe=this; start(); }
    public void onStart() {
        try {
            Intent i=new Intent().setClassName(getTargetContext(),base+"tv.ui.main.SplashActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivitySync(i);
        } catch(Throwable t){Log.e("SegmentProbe","launch",t);}
    }
    @Override public Activity newActivity(ClassLoader loader, String name, Intent intent)
            throws IllegalAccessException,InstantiationException,ClassNotFoundException {
        if (name.endsWith(".SplashActivity")) return new Screen();
        return super.newActivity(loader,name,intent);
    }

    public static class Screen extends Activity {
        SurfaceView video;
        FrameLayout root,frame,controls;
        PlaybackFragment fragment;
        Object player;
        TextView status;
        View bar;
        boolean colors, area, jumped;
        int skipCalls;
        SharedPreferences prefs;
        int phase;
        long last;
        Video item = new Video();
        public void onCreate(Bundle b) {
            super.onCreate(b);
            try {
                root=new FrameLayout(this);
                frame=new FrameLayout(this);
                controls=new FrameLayout(this);
                Class<?> res=cls(base+"tv.R$id");
                frame.setId(res.getField("surface_root").getInt(null));
                controls.setId(res.getField("playback_controls_dock").getInt(null));
                video=new SurfaceView(this);
                frame.addView(video);
                root.addView(frame);
                root.addView(controls);
                status=new TextView(this);
                status.setBackgroundColor(0xff333333);
                status.setTextColor(-1);
                status.setTextSize(20);
                controls.addView(status,new FrameLayout.LayoutParams(-2,-2));
                bar=(View)cls(base+"tv.ui.mod.leanback.misc.SeekBar").getConstructor(Context.class,android.util.AttributeSet.class).newInstance(this,null);
                bar.getClass().getMethod("setMax",int.class).invoke(bar,25000);
                controls.addView(bar,new FrameLayout.LayoutParams(-1,60,Gravity.BOTTOM));
                setContentView(root);
                fragment=new PlaybackFragment(){
                    public Context getContext(){return Screen.this;}
                    public View getSurfaceView(){return video;}
                    public void setPositionMs(long target){
                        if(target==18000) {skipCalls++;log("skip request "+target);}
                        super.setPositionMs(target);
                    }
                };
                Class<?> events=cls(base+"common.app.models.playback.listener.PlayerEventListener");
                Object listener=java.lang.reflect.Proxy.newProxyInstance(events.getClassLoader(),new Class[]{events},
                        (proxy,m,args)->m.getReturnType()==boolean.class?Boolean.FALSE:null);
                Object controller=cls(base+"common.exoplayer.controller.ExoPlayerController")
                        .getConstructor(Context.class,events).newInstance(this,listener);
                field("mExoPlayerController").set(fragment,controller);
                field("mPlayerInitializer").set(fragment,cls(base+"common.exoplayer.other.ExoPlayerInitializer")
                        .getConstructor(Context.class).newInstance(this));
                Method create=PlaybackFragment.class.getDeclaredMethod("createPlayer");
                create.setAccessible(true);
                create.invoke(fragment);
                player=field("mPlayer").get(fragment);
                prefs=getSharedPreferences("nesquik.tv.segments.v1",0);
                prefs.edit().putString("video."+id,"00:02-00:06 M\n00:10-00:13 Z(0,0,500,500)\n00:14-00:18 S").putInt("margin",250).putBoolean("enabled",true).apply();
                item.videoId=id;
                PlaybackFragment.class.getMethod("setVideo",Video.class).invoke(fragment,item);
                File f=new File(getCacheDir(),"test.mp4");
                try(InputStream in=probe.getContext().getAssets().open("test.mp4"); OutputStream out=new FileOutputStream(f)) {
                    byte[] buf=new byte[16384]; int n;
                    while ((n=in.read(buf))>0) out.write(buf,0,n);
                }
                Object ds=cls(exo+"upstream.DefaultDataSourceFactory").getConstructor(Context.class,String.class).newInstance(this,"Test");
                Object factory=cls(exo+"source.ProgressiveMediaSource$Factory").getConstructor(cls(exo+"upstream.DataSource$Factory")).newInstance(ds);
                Object source=factory.getClass().getMethod("createMediaSource",Uri.class).invoke(factory,Uri.fromFile(f));
                call("setVideoSurfaceView",SurfaceView.class,video);
                call("prepare",cls(exo+"source.MediaSource"),source);
                call("setPlayWhenReady",boolean.class,true);
                log("started");
                root.postDelayed(this::sample,300);
            } catch(Throwable t){Log.e("SegmentProbe","setup",t);}
        }
        void call(String method,Class<?> arg,Object value)throws Exception{
            player.getClass().getMethod(method,arg).invoke(player,value);
        }
        Object read(String name)throws Exception{return player.getClass().getMethod(name).invoke(player);}
        void seek(long ms)throws Exception{PlaybackFragment.class.getMethod("setPositionMs",long.class).invoke(fragment,ms);}
        void sample(){
            try {
                long t=(Long)read("getCurrentPosition");
                int state=(Integer)read("getPlaybackState");
                boolean hidden=root.getChildAt(1).getVisibility()==View.VISIBLE;
                String row=phase+" "+t+" "+state+" "+hidden+" "+read("getPlayWhenReady")+" "+read("getVolume");
                log(row);
                status.setText(row);
                bar.getClass().getMethod("setProgress",int.class).invoke(bar,(int)t);
                if(state==3 && !colors && t>500){
                    Bitmap b=Bitmap.createBitmap(bar.getWidth(),bar.getHeight(),Bitmap.Config.ARGB_8888);
                    bar.draw(new Canvas(b));
                    int brown=0,purple=0;
                    for(int x=0;x<b.getWidth();x++)for(int y=0;y<b.getHeight();y++){
                        int pixel=b.getPixel(x,y);
                        if(pixel==0xffa56540)brown++;
                        if(pixel==0xffa259ff)purple++;
                    }
                    log("timeline brown="+brown+" purple="+purple);
                    colors=brown>0 && purple>0;
                    b.recycle();
                }
                if(phase==4 && t>=10300 && t<12750 && hidden && !area){
                    Bitmap b=Bitmap.createBitmap(root.getWidth(),root.getHeight(),Bitmap.Config.ARGB_8888);
                    root.getChildAt(1).draw(new Canvas(b));
                    area=b.getPixel(60,60)==Color.BLACK && b.getPixel(b.getWidth()-60,b.getHeight()-60)==0;
                    log("zone pixels="+area);
                    b.recycle();
                }
                if(t>=18000 && t<19000 && skipCalls==1)jumped=true;
                if(state==3){
                    long elapsed=SystemClock.elapsedRealtime()-last;
                    switch(phase){
                        case 0: if(t>=3000){call("setPlayWhenReady",boolean.class,false);phase++;} break;
                        case 1: if(elapsed>3000){seek(7300);phase++;}break;
                        case 2: if(elapsed>3000){seek(3400);phase++;}break;
                        case 3: if(elapsed>3000){call("setPlaybackParameters",cls(exo+"PlaybackParameters"),
                                cls(exo+"PlaybackParameters").getConstructor(float.class).newInstance(1.5f));
                            call("setPlayWhenReady",boolean.class,true);phase++;}break;
                        case 4: if(t>=10500){prefs.edit().putBoolean("enabled",false).apply();phase++;}break;
                        case 5: if(elapsed>600){prefs.edit().putBoolean("enabled",true).apply();phase++;}break;
                        case 6: if(t>=19200){call("setPlayWhenReady",boolean.class,false);phase++;log("finished");
                            log("RESULT markers="+colors+" zone="+area+" jump="+jumped+" calls="+skipCalls);
                            Method show=cls("fr.nesquik.tv.Editor").getDeclaredMethod("open",Activity.class,String.class);
                            show.setAccessible(true);show.invoke(null,this,id);
                            root.postDelayed(() -> probe.finish(colors && area && jumped && skipCalls==1 ? Activity.RESULT_OK : Activity.RESULT_CANCELED,new Bundle()),6000);return;}break;
                    }
                    if(phase!=Integer.parseInt(row.substring(0,1))) last=SystemClock.elapsedRealtime();
                }
                root.postDelayed(this::sample,250);
            }catch(Throwable t){Log.e("SegmentProbe","sample",t);}
        }
    }
}
