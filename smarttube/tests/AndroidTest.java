package fr.nesquik.tv;

import android.app.*;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Looper;
import android.view.*;
import android.widget.*;
import com.google.android.exoplayer2.*;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.PlaybackFragment;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowDialog;
import java.time.Duration;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,manifest=Config.NONE,qualifiers="fr-rFR")
@LooperMode(LooperMode.Mode.PAUSED)
public class AndroidTest {
    Activity a;
    SharedPreferences prefs;
    PlaybackFragment fragment;
    View cover;
    long pos;
    int state=3;
    boolean play=true;
    float speed=1;
    Video video=new Video();
    String id="A1234567890";

    @Before public void setup() {
        a=Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout root=new FrameLayout(a), frame=new FrameLayout(a);
        frame.setId(android.R.id.content);
        View surface=new SurfaceView(a);
        frame.addView(surface);
        root.addView(frame);
        root.addView(new Button(a));
        a.setContentView(root);
        video.videoId=id;
        fragment=new PlaybackFragment(){
            public View getSurfaceView(){return surface;}
            public Video getVideo(){return video;}
        };
        prefs=Store.prefs(a);
        Store.save(prefs,id,"00:01-00:03",true,false,0);
        Mask.attach(fragment,new SimpleExoPlayer(){
            public long getCurrentPosition(){return pos;}
            public boolean getPlayWhenReady(){return play;}
            public int getPlaybackState(){return state;}
            public PlaybackParameters getPlaybackParameters(){
                PlaybackParameters p=new PlaybackParameters(); p.speed=speed;return p;
            }
        });
        cover=root.getChildAt(1);
        assertTrue(root.getChildAt(2) instanceof Button);
        assertFalse(cover.isFocusable() || cover.isClickable());
        assertEquals(Color.BLACK,((ColorDrawable)cover.getBackground()).getColor());
        idle(200);
    }
    void idle(int ms){shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));}
    void hidden(boolean value){assertEquals(value,cover.getVisibility()==View.VISIBLE);}
    @After public void close(){ Mask.detach(fragment); }
    @Test public void playback() {
        hidden(false); pos=1000; idle(500);hidden(true);
        play=false;Mask.event(); idle(60000);hidden(true);
        state=2;pos=3000;Mask.event();hidden(true);
        state=3;Mask.event();hidden(false);
        Mask.seek(2000);hidden(true);pos=2000;idle(150);hidden(true);
        Mask.seek(0);pos=0;Mask.event();idle(150);hidden(false);
        play=true;speed=2;pos=900;Mask.event();pos=1000;idle(50);hidden(true);
        pos=3000;idle(500);hidden(false);
    }
    @Test public void preferences() {
        pos=1500;Mask.event();hidden(true);
        Store.save(prefs,id,"00:01-00:03",false,false,0);hidden(false);
        Store.save(prefs,id,"00:01-00:03",true,false,0);hidden(true);
        video.videoId="Z1234567890";Mask.video(fragment,video);hidden(false);
        video.videoId=id;Mask.video(fragment,video);hidden(true);
        Store.save(prefs,id,"",true,true,0);hidden(false);
        assertEquals("",prefs.getString(Store.key(id),null));
        Store.save(prefs,id,"",true,false,0);assertFalse(prefs.contains(Store.key(id)));
        Mask.detach(fragment);assertNull(cover.getParent());
    }
    static EditText input(View v) {
        if(v instanceof EditText)return (EditText)v;
        if(v instanceof ViewGroup){
            ViewGroup group=(ViewGroup)v;
            for(int i=0;i<group.getChildCount();i++){
                EditText child=input(group.getChildAt(i));if(child!=null)return child;
            }
        }
        return null;
    }
    @Test public void editor() {
        Editor.open(a,id);idle(10);
        AlertDialog d=(AlertDialog)ShadowDialog.getLatestDialog();
        EditText text=input(d.getWindow().getDecorView());
        text.setText("00:25-00:20");d.getButton(-1).performClick();
        assertTrue(d.isShowing());assertNotNull(text.getError());
        assertEquals("00:01-00:03",prefs.getString(Store.key(id),""));
        text.setText("01:00:00-01:05:12\n00:03-00:05\n00:02-00:04");d.getButton(-1).performClick();
        assertEquals("00:02-00:05\n01:00:00-01:05:12",prefs.getString(Store.key(id),""));
        assertFalse(d.isShowing());
    }
    @Test public void multilineInputConnection() {
        Editor.open(a,id);idle(50);
        AlertDialog d=(AlertDialog)ShadowDialog.getLatestDialog();
        EditText text=input(d.getWindow().getDecorView());
        assertTrue(text.hasFocus());
        android.view.inputmethod.EditorInfo info=new android.view.inputmethod.EditorInfo();
        android.view.inputmethod.InputConnection keyboard=text.onCreateInputConnection(info);
        assertNotNull(keyboard);
        assertTrue((info.inputType & android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE)!=0);
        assertTrue(keyboard.setSelection(0,text.length()));
        assertTrue(keyboard.commitText("00:12-00:27\r\n02:40-02:42 04:15-04:39\u202807:09-07:38\n01:04:15-01:04:39",1));
        d.getButton(-1).performClick();
        String expected="00:12-00:27\n02:40-02:42\n04:15-04:39\n07:09-07:38\n01:04:15-01:04:39";
        assertEquals(expected,prefs.getString(Store.key(id),""));
        Editor.open(a,id);idle(50);
        d=(AlertDialog)ShadowDialog.getLatestDialog();
        text=input(d.getWindow().getDecorView());
        assertEquals(expected,text.getText().toString());
        d.getButton(-3).performClick();
        assertEquals(0,text.length());
        assertEquals(expected,prefs.getString(Store.key(id),""));
        d.getButton(-1).performClick();
        assertFalse(prefs.contains(Store.key(id)));
    }
}
