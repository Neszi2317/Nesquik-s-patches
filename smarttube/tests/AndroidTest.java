package fr.nesquik.tv;

import android.app.*;
import android.content.SharedPreferences;
import android.graphics.*;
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
    long pos; int jumps; boolean stuck;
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
            public void setPositionMs(long target){jumps++; if (!stuck) pos=target; Mask.event();}
        };
        prefs=Store.prefs(a);
        Store.save(prefs,id,"00:01-00:03",true,false,0);
        Mask.attach(fragment,new SimpleExoPlayer(){
            public long getCurrentPosition(){return pos;}
            public long getDuration(){return 20000;}
            public boolean getPlayWhenReady(){return play;}
            public int getPlaybackState(){return state;}
            public PlaybackParameters getPlaybackParameters(){
                PlaybackParameters p=new PlaybackParameters(); p.speed=speed;return p;
            }
        });
        cover=root.getChildAt(1);
        assertTrue(root.getChildAt(2) instanceof Button);
        assertFalse(cover.isFocusable() || cover.isClickable());
        assertTrue(cover instanceof Curtain);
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
    @Test public void skipOnlyWhilePlayingAndAvoidLoop(){
        Store.save(prefs,id,"00:01-00:04 S\n00:03-00:06 S\n00:10-00:12 M",true,false,250);
        pos=850;Mask.event();idle(400);hidden(true);assertEquals(0,jumps);
        pos=2000;play=false;Mask.event();idle(500);hidden(true);assertEquals(0,jumps);
        state=2;play=true;Mask.event();idle(500);assertEquals(0,jumps);
        state=3;Mask.event();idle(500);assertEquals(6000,pos);assertEquals(1,jumps);
        pos=6500;Mask.event();hidden(false);
        stuck=true;pos=2100;Mask.event();idle(4000);hidden(true);assertEquals(2,jumps);
        pos=11000;Mask.event();idle(500);hidden(true);assertEquals(2,jumps);
        pos=2600;Mask.event();prefs.edit().putBoolean("enabled",false).apply();
        idle(500);hidden(false);assertEquals(2,jumps);
    }
    @Test public void parsePhoneCoordinatesAndFlattenedInput(){
        Segments list=Segments.parse("00:01 - 00:04 Z(0,0,500,500) 00:02-00:08 S 00:03-00:05 M 00:01-00:04 Z(600,0,400,300)");
        assertEquals(4,list.size());
        assertEquals(8000,list.skipTarget(2200));
        assertEquals(-1,list.skipTarget(8000));
        assertEquals(list.toString(),Segments.parse(list.toString()).toString());
        Segments.Window window=new Segments.Window();
        window.update(list,1100,0,0); assertEquals(2,window.visible.length);
        window.update(list,4000,0,0); assertEquals(0,window.visible.length);
        window.update(list,3000,0,0); assertEquals(2,window.visible.length);
        for(String invalid:new String[]{"Z(0,0,0,200)","Z(200,0,900,20)","S M","Z(0,0,50,1001)"}) {
            try {Segments.parse("00:00-00:01 "+invalid); fail(invalid);} catch(IllegalArgumentException ok){}
        }
    }
    @Test public void adjustZoneByRemote(){
        ZoneEditor edit=new ZoneEditor(a,new TextView(a),new Segments.Zone(500,500,500,500));
        edit.onKeyDown(22,new KeyEvent(0,22));
        assertEquals(500,edit.value().x);
        edit.onKeyDown(21,new KeyEvent(0,21));assertEquals(495,edit.value().x);
        edit.performClick();edit.onKeyDown(22,new KeyEvent(0,22));
        assertEquals(505,edit.value().w);
    }
    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void actualPixelsAndSponsorLayer(){
        Store.save(prefs,id,"00:02-00:06 Z(0,0,500,500)\n00:08-00:10 S\n00:12-00:14",true,false,0);
        pos=3000;Mask.event();idle(20);
        Bitmap b=Bitmap.createBitmap(1000,600,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(b);
        fragment.getSurfaceView().layout(0,0,1000,600);
        cover.layout(0,0,1000,600);
        canvas.drawColor(Color.GREEN);cover.draw(canvas);
        assertEquals(Color.BLACK,b.getPixel(100,100));
        assertEquals(Color.GREEN,b.getPixel(700,400));
        Mask.markers(new View(a),canvas,new RectF(0,500,1000,510));
        assertEquals(Timeline.MASK,b.getPixel(150,508));
        assertEquals(Timeline.SKIP,b.getPixel(450,508));
        assertEquals(Timeline.MASK,b.getPixel(650,508));
        assertEquals(Color.GREEN,b.getPixel(450,501));
        assertEquals(Color.GREEN,b.getPixel(950,508));
        pos=12100;Mask.event();cover.draw(canvas);assertEquals(Color.BLACK,b.getPixel(950,508));
    }
    void choose(int index) {
        idle(100);
        AlertDialog d=(AlertDialog)ShadowDialog.getLatestDialog();
        assertTrue(d.isShowing());
        ListView list=d.getListView();
        assertNotNull(list);
        list.performItemClick(list.getAdapter().getView(index,null,list),index,index);
        idle(80);
    }
    @Test public void menuCopyReuseAndSkipAll(){
        EditText text=new EditText(a);
        text.setText("00:01-00:04 Z(20,40,300,100)\n00:05-00:06");
        Actions.choose(text);choose(0);choose(4);
        assertEquals("Z(20,40,300,100)",prefs.getString("copiedZone",null));
        android.content.ClipboardManager cb=(android.content.ClipboardManager)a.getSystemService("clipboard");
        assertEquals("Z(20,40,300,100)",cb.getPrimaryClip().getItemAt(0).getText().toString());
        Actions.choose(text);choose(1);choose(5);
        assertTrue(text.getText().toString().endsWith("00:05-00:06 Z(20,40,300,100)"));
        Actions.choose(text);choose(0);choose(1);
        assertTrue(text.getText().toString().startsWith("00:01-00:04 S"));
        Actions.choose(text);choose(2);
        assertEquals("00:01-00:04 S\n00:05-00:06 S",text.getText().toString());
        Actions.choose(text);choose(0);choose(6);
        assertEquals("00:05-00:06 S",text.getText().toString());
        assertEquals("00:01-00:03",prefs.getString(Store.key(id),null));
    }
    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void centeredMenuIcon() throws Exception {
        java.lang.reflect.Method method=Editor.class.getDeclaredMethod("icon",android.content.Context.class);
        method.setAccessible(true);
        Editor.CenteredEye eye=new Editor.CenteredEye((android.graphics.drawable.BitmapDrawable)method.invoke(null,a));
        for(int size:new int[]{16,24,36}){
            Paint p=new Paint();p.setTextSize(size);
            Paint.FontMetricsInt fm=new Paint.FontMetricsInt();
            int advance=eye.getSize(p," ",0,1,fm);
            assertEquals(p.getFontMetricsInt().descent,fm.descent);
            Bitmap b=Bitmap.createBitmap(80,100,Bitmap.Config.ARGB_8888);
            eye.draw(new Canvas(b)," ",0,1,0,0,66,100,p);
            int top=100,bottom=-1;
            for(int y=0;y<100;y++)for(int x=0;x<advance;x++)if(Color.alpha(b.getPixel(x,y))>48){
                top=Math.min(top,y);bottom=Math.max(bottom,y);
            }
            assertTrue(bottom>top);
            assertEquals(66+(p.ascent()+p.descent())/2,(bottom+top+1)/2f,1.2f);
        }
    }
    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void roundedBackgrounds(){
        Bitmap b=Bitmap.createBitmap(240,120,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(b);
        Paint paint=new Paint(0);
        paint.setColor(0xcc000000);
        CaptionCorners.line(canvas,new Rect(10,10,230,60),paint);
        CaptionCorners.rounded(canvas,10,60,150,110,paint);
        assertFalse(paint.isAntiAlias());
        assertEquals(0xcc000000,paint.getColor());
        for(int[] point:new int[][]{{10,10},{229,10},{10,59},{229,59},{10,109},{149,109},{170,61}})
            assertEquals(0,b.getPixel(point[0],point[1]));
        for(int y=10;y<110;y++)assertEquals(0xcc000000,b.getPixel(70,y));
    }
    void confirmZone(Dialog overlay,int choice){
        overlay.dispatchKeyEvent(new KeyEvent(0,KeyEvent.KEYCODE_BACK));
        overlay.dispatchKeyEvent(new KeyEvent(1,KeyEvent.KEYCODE_BACK));
        idle(100);
        AlertDialog confirm=(AlertDialog)ShadowDialog.getLatestDialog();
        confirm.getButton(choice).performClick();
        idle(100);
    }
    @Test public void liveDraft(){
        pos=4500;
        LiveEdit live=new LiveEdit(id,a,pos);
        Editor.open(a,id,live);idle(100);
        EditText text=input(live.editor.getWindow().getDecorView());
        assertTrue(live.editor.getCurrentFocus() instanceof Button);
        live.editor.getCurrentFocus().performClick();idle(100);
        Dialog overlay=ShadowDialog.getLatestDialog();
        assertTrue(overlay.getCurrentFocus() instanceof ZoneEditor);
        overlay.dispatchKeyEvent(new KeyEvent(0,KeyEvent.KEYCODE_DPAD_RIGHT));
        confirmZone(overlay,-1);
        assertTrue(live.editor.isShowing());
        assertEquals("00:01-00:03 M\n00:04.500-00:14.500 Z(305,300,400,400)",text.getText().toString());
        assertEquals("00:01-00:03",prefs.getString(Store.key(id),null));
        live.editor.getButton(-1).performClick();idle(100);
        assertEquals(text.getText().toString(),prefs.getString(Store.key(id),null));
    }
    @Test public void liveReplaceCancelAndVideoChange(){
        LiveEdit live=new LiveEdit(id,a,1500);
        Editor.open(a,id,live);idle(100);
        EditText text=input(live.editor.getWindow().getDecorView());
        live.here(text);idle(100);
        confirmZone(ShadowDialog.getLatestDialog(),-2);
        assertEquals("00:01-00:03",text.getText().toString());
        live.here(text);idle(100);
        confirmZone(ShadowDialog.getLatestDialog(),-1);
        assertEquals("00:01-00:03 Z(300,300,400,400)",text.getText().toString());
        live.here(text);idle(100);
        Dialog overlay=ShadowDialog.getLatestDialog();
        overlay.dispatchKeyEvent(new KeyEvent(0,KeyEvent.KEYCODE_DPAD_LEFT));
        video.videoId="Z1234567890";Mask.video(fragment,video);
        confirmZone(overlay,-1);
        assertEquals("00:01-00:03 Z(300,300,400,400)",text.getText().toString());
        assertEquals("00:01-00:03",prefs.getString(Store.key(id),null));
    }
}
