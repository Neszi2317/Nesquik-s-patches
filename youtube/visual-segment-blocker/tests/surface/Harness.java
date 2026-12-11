package fr.nesquik.visual;
import android.app.*;
import android.view.*;
import android.widget.*;
import android.graphics.*;
import android.media.MediaPlayer;
import android.os.*;
import app.morphe.extension.shared.Utils;
import app.morphe.extension.youtube.addon.AddOnApi;
import app.morphe.extension.youtube.patches.VideoInformation;

public class Harness extends Activity implements SurfaceHolder.Callback {
    MediaPlayer mp;
    FrameLayout render;
    TextView time;
    boolean started;
    final String id="A1234567890";
    public void onCreate(Bundle b) {
        super.onCreate(b);
        Utils.host=this;
        Blocker.register();
        FrameLayout root=new FrameLayout(this);
        render=new FrameLayout(this);
        Blocker.attach(render);
        SurfaceView video=new SurfaceView(this);
        render.addView(video);
        root.addView(render);
        time=new TextView(this);
        time.setTextColor(Color.WHITE);
        time.setTextSize(20);
        time.setBackgroundColor(0x88333333);
        root.addView(time,new FrameLayout.LayoutParams(-2,-2,Gravity.TOP));
        Button button=new Button(this);
        button.setText("Segments");
        button.setOnClickListener(v->Editor.edit(this,id));
        root.addView(button,new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.RIGHT));
        Button pip=new Button(this);
        pip.setText("PiP");
        pip.setOnClickListener(v->enterPictureInPictureMode(new PictureInPictureParams.Builder().build()));
        root.addView(pip,new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.LEFT));
        setContentView(root);
        video.getHolder().addCallback(this);
    }
    public void surfaceCreated(SurfaceHolder holder) {
        try {
            if (mp!=null) {mp.setDisplay(holder);return;}
            Segments.Library l = new Segments.Library();
            l.videos.put(id,Segments.parse("00:00-00:04\n00:08-00:12"));
            Blocker.save(this,l);
            AddOnApi.start.run();
            VideoInformation.id=id;
            AddOnApi.id.accept(id);
            mp=new MediaPlayer();
            VideoInformation.mp=mp;
            mp.setDisplay(holder);
            try (android.content.res.AssetFileDescriptor fd=getAssets().openFd("movie.mp4")) {
                mp.setDataSource(fd.getFileDescriptor(),fd.getStartOffset(),fd.getLength());
            }
            mp.setLooping(true);
            mp.setOnPreparedListener(m->{
                started=true;
                m.start(); AddOnApi.state.accept("PLAYING"); tick();
            });
            mp.prepareAsync();
        } catch(Exception e) {throw new RuntimeException(e);}
    }
    void tick(){
        if (!started) return;
        long pos=mp.getCurrentPosition();
        time.setText("  "+pos+" ms   "+(mp.isPlaying()?"PLAY":"STOP")+"  ");
        AddOnApi.tick.accept(pos);
        time.postDelayed(this::tick,500);
    }
    public void surfaceDestroyed(SurfaceHolder h){if(mp!=null)mp.setDisplay(null);}
    public void surfaceChanged(SurfaceHolder h,int f,int w,int x){}
    public void onDestroy(){started=false; if(mp!=null)mp.release();super.onDestroy();}
}
