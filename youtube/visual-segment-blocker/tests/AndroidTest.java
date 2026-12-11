package fr.nesquik.visual;

import android.app.*;
import android.content.Context;
import android.graphics.*;
import android.os.Looper;
import android.view.*;
import android.widget.*;
import app.morphe.extension.shared.Utils;
import app.morphe.extension.youtube.addon.AddOnApi;
import app.morphe.extension.youtube.patches.VideoInformation;
import app.morphe.extension.youtube.patches.LoadVideoPatch.InlinePlaybackInterface;
import app.morphe.extension.youtube.patches.components.PlayerFlyoutMenuComponentsFilter;
import app.morphe.extension.youtube.patches.utils.FlyoutUtils;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowAlertDialog;
import java.time.Duration;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,manifest=Config.NONE,qualifiers="fr-rFR")
@LooperMode(LooperMode.Mode.PAUSED)
public class AndroidTest {
    Activity a;
    FrameLayout renderer;
    static final String A="A1234567890", B="b_123456789";
    @Before public void setup() {
        a = Utils.host = Robolectric.buildActivity(Activity.class).setup().get();
        Blocker.register();
        AddOnApi.state.accept("PLAYING");
        renderer = new FrameLayout(a);
        Blocker.attach(renderer);
        a.setContentView(renderer);
        idle(0);
    }
    void idle(int ms) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms)); }
    void video(String id,long time) {
        VideoInformation.id=id;
        VideoInformation.time=time;
        AddOnApi.id.accept(id); idle(0);
    }
    void save() throws Exception {
        Segments.Library l = new Segments.Library();
        l.margin=0;
        l.videos.put(A,Segments.parse("00:00 - 00:01\n00:03 - 00:05"));
        Blocker.save(a,l);
    }
    static EditText input(View view) {
        if (view instanceof EditText) return (EditText)view;
        if (view instanceof ViewGroup) {
            ViewGroup group=(ViewGroup)view;
            for(int i=0;i<group.getChildCount();i++){
                EditText child=input(group.getChildAt(i));
                if (child!=null) return child;
            }
        }
        return null;
    }
    boolean black() throws Exception {
        var f=Blocker.class.getDeclaredField("views");
        f.setAccessible(true);
        var cover = ((java.util.Map<?,?>)f.get(null)).get(renderer);
        var shown=cover.getClass().getDeclaredField("shown"); shown.setAccessible(true);
        assertEquals(Color.BLACK,((android.graphics.drawable.ColorDrawable)cover).getColor());
        assertEquals(255,((android.graphics.drawable.ColorDrawable)cover).getAlpha());
        if(shown.getBoolean(cover)){
            assertEquals(renderer.getWidth(),((android.graphics.drawable.ColorDrawable)cover).getBounds().width());
            assertEquals(renderer.getHeight(),((android.graphics.drawable.ColorDrawable)cover).getBounds().height());
        }
        return shown.getBoolean(cover);
    }

    @Test public void menuCapturesCardBeforeClick() throws Exception {
        video(B,5000);
        Editor.newCard(new Object()); Editor.card(A); FlyoutUtils.id=A;
        assertEquals(5,Editor.menu(new Object(),4));
        assertEquals("Masquer des passages",FlyoutUtils.label);
        FlyoutUtils.id=B;
        FlyoutUtils.action.onClick(renderer);
        AlertDialog d=ShadowAlertDialog.getLatestAlertDialog();
        EditText t=input(d.getWindow().getDecorView());
        t.setText("0:01-0:03\n0:02-0:06");
        d.getButton(-1).performClick();
        String stored=a.getSharedPreferences("nesquik_visual_v1",Context.MODE_PRIVATE).getString("backup",null);
        Segments.Library saved=Segments.Library.decode(stored);
        assertEquals("00:01 - 00:06",saved.videos.get(A).toString());
        assertFalse(saved.videos.containsKey(B));
        Editor.edit(a,A);
        d=ShadowAlertDialog.getLatestAlertDialog();
        t=input(d.getWindow().getDecorView());
        assertEquals("00:01 - 00:06",t.getText().toString());
        t.setText("00:99 - 00:01"); d.getButton(-1).performClick();
        assertTrue(d.isShowing()); assertNotNull(t.getError());
        t.setText(""); d.getButton(-1).performClick();
        assertTrue(Blocker.data(a).videos.isEmpty());
    }

    @Test public void staleCardAndPlayerMenu() {
        video(B,100);
        Editor.newCard(new Object()); FlyoutUtils.id=A;
        assertEquals(2,Editor.menu(null,2));
        Editor.card(A); FlyoutUtils.id=B;
        assertEquals(2,Editor.menu(null,2));
        FlyoutUtils.id="";
        assertEquals(2,Editor.menu(null,2));
        PlayerFlyoutMenuComponentsFilter.player=true;
        Editor.newCard(new Object()); // A failed card lookup must not inherit the player.
        assertEquals(2,Editor.menu(null,2));
        assertEquals(3,Editor.menu(null,2));
    }

    @Test @Config(qualifiers="en-rUS-sw800dp-land")
    public void tabletMenu() {
        Editor.newCard(new Object()); Editor.card(A); FlyoutUtils.id=A;
        assertEquals(1,Editor.menu(null,0));
        assertEquals("Hide visual segments",FlyoutUtils.label);
        FlyoutUtils.action.onClick(renderer);
        assertTrue(ShadowAlertDialog.getLatestAlertDialog().isShowing());
        Editor.manage(a);
        assertNotNull(input(ShadowAlertDialog.getLatestAlertDialog().getWindow().getDecorView()));
    }

    @Test public void startupResumeResizeSeekPauseAutoplay() throws Exception {
        save(); assertTrue(black());
        video(A,0); assertTrue(black()); assertTrue(Blocker.guardPreview());
        renderer.layout(0,0,1920,1080); assertTrue(black());
        video(A,1000); assertFalse(black());
        Blocker.seek(3200); assertTrue(black());
        VideoInformation.time=3200; idle(200); assertTrue(black());
        AddOnApi.state.accept("PAUSED"); idle(2500); assertTrue(black());
        Blocker.seek(1800); VideoInformation.time=1800; idle(210); assertFalse(black());
        video(A,3500); assertTrue(black());
        VideoInformation.id=""; AddOnApi.start.run(); idle(1); assertTrue(black());
        video(B,0); assertFalse(black()); assertFalse(Blocker.guardPreview());
        video(A,4200); assertTrue(black());
        a.setContentView(new View(a)); assertFalse(black());
        a.setContentView(renderer); assertTrue(black());
    }

    @Test public void slowSeek() throws Exception {
        save(); video(A,1700); assertFalse(black());
        Blocker.seek(3500); idle(800); assertTrue(black());
        VideoInformation.time=3500; idle(100); assertTrue(black());
        Blocker.seek(6200); VideoInformation.time=6200; idle(210); assertFalse(black());
    }

    @Test public void speedAndBoundaries() throws Exception {
        save(); VideoInformation.speed=2;
        video(A,2000); assertFalse(black());
        VideoInformation.time=2960; idle(480); assertTrue(black());
        VideoInformation.time=3000; idle(24); assertTrue(black());
        VideoInformation.time=5000; idle(1000); assertFalse(black());
        VideoInformation.speed=0.5f;
        video(A,2800); assertFalse(black());
        VideoInformation.time=2990; idle(380); assertTrue(black());
    }

    @Test public void autoplayBlockReversible() throws Exception {
        int[] count={0};
        Blocker.inline(new InlinePlaybackInterface() {
            public void patch_blockInlinePlayback(int reason){count[0]++;}
            public void patch_unblockInlinePlayback(int reason){count[0]--;}
        });
        save(); save(); assertEquals(1,count[0]); video(A,0);
        Segments.Library l = Blocker.data(a); l.enabled=false; Blocker.save(a,l);
        assertFalse(black()); assertEquals(0,count[0]);
        l.enabled=true; Blocker.save(a,l); assertTrue(black()); assertEquals(1,count[0]);
        l.videos.clear(); Blocker.save(a,l); assertEquals(0,count[0]); assertFalse(black());
    }
}
