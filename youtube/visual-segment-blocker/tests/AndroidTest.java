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
import org.robolectric.shadows.ShadowDialog;
import java.time.Duration;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,manifest=Config.NONE,qualifiers="fr-rFR")
@LooperMode(LooperMode.Mode.PAUSED)
public class AndroidTest {
    Activity a;
    FrameLayout renderer;
    static final String A="A1234567890", B="b_123456789";
    @Before public void setup() throws Exception {
        // Robolectric can reuse a class loader across tests. Start each with a fresh player.
        VideoInformation.id="";
        VideoInformation.time=0;
        VideoInformation.speed=1;
        VideoInformation.length=60000;
        VideoInformation.live=VideoInformation.reject=VideoInformation.crash=VideoInformation.delayed=false;
        VideoInformation.calls=0;
        PlayerFlyoutMenuComponentsFilter.player=false;
        FlyoutUtils.id="";
        a = Utils.host = Robolectric.buildActivity(Activity.class).setup().get();
        Blocker.register();
        Blocker.save(a,new Segments.Library());
        AddOnApi.start.run();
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
        Dialog d=ShadowDialog.getLatestDialog();
        EditText t=input(d.getWindow().getDecorView());
        t.setText("0:01-0:03\n0:02-0:06");
        d.findViewById(android.R.id.button1).performClick();
        String stored=a.getSharedPreferences("nesquik_visual_v1",Context.MODE_PRIVATE).getString("backup",null);
        Segments.Library saved=Segments.Library.decode(stored);
        assertEquals("00:01 - 00:06",saved.videos.get(A).toString());
        assertFalse(saved.videos.containsKey(B));
        Editor.edit(a,A);
        d=ShadowDialog.getLatestDialog();
        t=input(d.getWindow().getDecorView());
        assertEquals("00:01 - 00:06",t.getText().toString());
        t.setText("00:99 - 00:01"); d.findViewById(android.R.id.button1).performClick();
        assertTrue(d.isShowing()); assertNotNull(t.getError());
        t.setText(""); d.findViewById(android.R.id.button1).performClick();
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
        assertTrue(ShadowDialog.getLatestDialog().isShowing());
        Editor.manage(a);
        assertNotNull(input(ShadowDialog.getLatestDialog().getWindow().getDecorView()));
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
        InlinePlaybackInterface controller = new InlinePlaybackInterface() {
            public void patch_blockInlinePlayback(int reason){count[0]++;}
            public void patch_unblockInlinePlayback(int reason){count[0]--;}
        };
        Blocker.inline(controller);
        save(); save(); assertEquals(1,count[0]); video(A,0);
        Segments.Library l = Blocker.data(a); l.enabled=false; Blocker.save(a,l);
        assertFalse(black()); assertEquals(0,count[0]);
        l.enabled=true; Blocker.save(a,l); assertTrue(black()); assertEquals(1,count[0]);
        l.videos.clear(); Blocker.save(a,l); assertEquals(0,count[0]); assertFalse(black());
        // The real feed owns this controller. The extension only keeps a weak reference.
        java.lang.ref.Reference.reachabilityFence(controller);
    }

    @Test public void settingsFollowMorpheStructure() {
        android.preference.PreferenceFragment fragment = new android.preference.PreferenceFragment() {};
        a.getFragmentManager().beginTransaction().add(fragment,"morphe").commitNow();
        android.preference.PreferenceManager manager = fragment.getPreferenceManager();
        for (String key : new String[]{"morphe_video_screen","morphe_settings_screen_12_video",
                "morphe_player_screen_sort_by_title",""}) {
            android.preference.PreferenceScreen root = manager.createPreferenceScreen(a);
            fragment.setPreferenceScreen(root);
            android.preference.PreferenceScreen target = root;
            if (!key.isEmpty()) {
                target = manager.createPreferenceScreen(a);
                target.setKey(key);
                root.addPreference(target);
            }
            Editor.settings(fragment);
            Editor.settings(fragment);
            assertEquals(1, root.getPreferenceCount());
            assertEquals(1, target.getPreferenceCount());
            assertEquals("nesquik_visual",target.getPreference(0).getKey());
            assertEquals("Visual Segment Blocker",target.getPreference(0).getTitle());
        }
    }

    private static void snapshot(Bitmap bitmap, String name) throws Exception {
        String dir = System.getProperty("visual.snapshots");
        if (dir == null) return;
        try (var stream = new java.io.FileOutputStream(new java.io.File(dir, name + ".png"))) {
            assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream));
        }
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers="fr-rFR-xxxhdpi")
    public void menuEyeAcceptsNativeImageTint() throws Exception {
        Editor.newCard(new Object()); Editor.card(A); FlyoutUtils.id=A;
        Editor.menu(null,0);
        ImageView view = new ImageView(a);
        view.setImageDrawable(FlyoutUtils.lastIcon);
        view.setScaleType(ImageView.ScaleType.FIT_CENTER);
        view.layout(0,0,96,96);
        for (int color : new int[]{Color.WHITE, Color.BLACK}) {
            view.setImageTintList(android.content.res.ColorStateList.valueOf(color));
            Bitmap icon=Bitmap.createBitmap(96,96,Bitmap.Config.ARGB_8888);
            icon.eraseColor(color == Color.WHITE ? Color.BLACK : Color.WHITE);
            view.draw(new Canvas(icon));
            // Allow for antialiasing of the diagonal stroke.
            for (int x : new int[]{24,48,72}) {
                int pixel = icon.getPixel(x,x);
                assertTrue(Math.abs(Color.red(pixel) - Color.red(color)) < 45);
                assertEquals(Color.red(pixel),Color.green(pixel));
                assertEquals(Color.red(pixel),Color.blue(pixel));
            }
            assertNotEquals(color,icon.getPixel(4,4));
            snapshot(icon,color == Color.WHITE ? "eye-dark" : "eye-light");
        }
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers="fr-rFR-w360dp-h780dp-notnight-xhdpi")
    public void youtubeDarkOnLightAndroid() throws Exception { checkPanel(true); }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers="fr-rFR-w360dp-h780dp-night-xhdpi")
    public void youtubeLightOnDarkAndroid() throws Exception { checkPanel(false); }

    void checkPanel(boolean dark) throws Exception {
        app.morphe.extension.shared.theme.ThemeUtils.dark=dark;
        video(A,3000);
        Editor.edit(a,A);
        idle(0);
        Dialog dialog=ShadowDialog.getLatestDialog();
        ViewGroup content = dialog.findViewById(android.R.id.content);
        View panel=content.getChildAt(0);
        int width=dialog.getWindow().getAttributes().width;
        int height=a.getResources().getDisplayMetrics().heightPixels;
        panel.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.AT_MOST));
        panel.layout(0,0,width,panel.getMeasuredHeight());
        int ink=dark ? Color.WHITE : Color.BLACK;
        EditText edit=input(panel);
        assertEquals(ink, edit.getCurrentTextColor());
        Button save=panel.findViewById(android.R.id.button1);
        assertEquals(dark ? Color.BLACK : Color.WHITE,save.getCurrentTextColor());
        assertEquals("Enregistrer",save.getText().toString());
        assertEquals(1,save.getLineCount());
        Bitmap render=Bitmap.createBitmap(width,panel.getHeight(),Bitmap.Config.ARGB_8888);
        panel.draw(new Canvas(render));
        assertEquals(dark ? 0xFF080808 : Color.WHITE,render.getPixel(width/2,10));
        snapshot(render,dark ? "editor-dark" : "editor-light");
        edit.setText("00:15 - 00:28 M\n01:32 - 01:45 S\n04:10 - 05:23 Z(100,50,400,300)");
        click(dialog,"Personnaliser les passages  ▾");
        idle(1);
        panel.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.AT_MOST));
        panel.layout(0,0,width,panel.getMeasuredHeight());
        Bitmap expanded=Bitmap.createBitmap(width,panel.getHeight(),Bitmap.Config.ARGB_8888);
        panel.draw(new Canvas(expanded));
        snapshot(expanded,dark ? "actions-dark" : "actions-light");
        // Footer should remain visible when the IME reduces the available height.
        panel.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height/3,View.MeasureSpec.AT_MOST));
        panel.layout(0,0,width,panel.getMeasuredHeight());
        View footer=(View)save.getParent();
        assertTrue(footer.getTop()>0 && footer.getBottom()<=height/3);
        dialog.findViewById(android.R.id.button2).performClick();
        assertFalse(dialog.isShowing());
    }

    static void click(Dialog dialog, String label) {
        java.util.ArrayList<View> buttons = new java.util.ArrayList<>();
        dialog.getWindow().getDecorView().findViewsWithText(buttons,label,View.FIND_VIEWS_WITH_TEXT);
        for (View v : buttons) {
            if (v instanceof Button && ((Button)v).getText().toString().equals(label)) {
                assertTrue(v.performClick());
                return;
            }
        }
        fail("Missing button " + label);
    }

    @Test public void addStampAndRestoreInThemedDialogs() throws Exception {
        Blocker.save(a,new Segments.Library());
        video(A,3000);
        Editor.edit(a,A);
        Dialog dialog=ShadowDialog.getLatestDialog();
        click(dialog,"Ajouter");
        Dialog range=ShadowDialog.getLatestDialog();
        assertNotSame(dialog,range);
        input(range.getWindow().getDecorView()).setText("00:00 - 00:01");
        click(range,"Ajouter");
        assertFalse(range.isShowing());
        click(dialog,"Début");
        VideoInformation.time=6000;
        click(dialog,"Fin");
        click(dialog,"Enregistrer");
        assertEquals(2,Blocker.data(a).videos.get(A).size());
        String backup=Blocker.data(a).encode();
        Editor.manage(a);
        Dialog library=ShadowDialog.getLatestDialog();
        EditText margin=input(library.getWindow().getDecorView());
        margin.setText("10001");
        click(library,"Appliquer");
        assertTrue(library.isShowing());
        assertNotNull(margin.getError());
        margin.setText("123");
        click(library,"Appliquer");
        assertEquals(123,Blocker.data(a).margin);
        Editor.manage(a);
        click(ShadowDialog.getLatestDialog(),"Restaurer une sauvegarde JSON");
        Dialog restore=ShadowDialog.getLatestDialog();
        input(restore.getWindow().getDecorView()).setText(backup);
        click(restore,"Remplacer");
        assertFalse(restore.isShowing());
        assertEquals(250,Blocker.data(a).margin);
        assertEquals(2,Blocker.data(a).videos.get(A).size());
    }

    private void loadActions(String ranges,int margin) throws Exception {
        VideoInformation.id="";
        VideoInformation.time=0;
        VideoInformation.calls=0;
        VideoInformation.length=60000;
        VideoInformation.live=VideoInformation.reject=VideoInformation.crash=VideoInformation.delayed=false;
        VideoInformation.speed=1;
        AddOnApi.start.run();
        Segments.Library l = new Segments.Library();
        l.margin=margin;
        l.videos.put(A,Segments.parse(ranges));
        Blocker.save(a,l);
    }

    @Test public void delayedSkipMasksUntilConfirmedAndRearmsOnRewind() throws Exception {
        loadActions("00:02 - 00:04 S",250);
        VideoInformation.delayed=true;
        video(A,1750);
        assertTrue(black()); assertEquals(0,VideoInformation.calls);
        VideoInformation.time=2000; idle(251);
        assertEquals(1,VideoInformation.calls);
        assertEquals(4000,VideoInformation.requested);
        assertTrue(black());
        VideoInformation.time=0; idle(450); assertTrue(black());
        VideoInformation.time=2600; idle(450); assertTrue(black());
        assertEquals(1,VideoInformation.calls);
        VideoInformation.time=4000; idle(120); assertTrue(black());
        video(A,4250); assertFalse(black());
        Blocker.seek(2800); VideoInformation.time=2800; idle(1);
        assertEquals(2,VideoInformation.calls);
        video(B,3100); assertFalse(black());
    }

    @Test public void maskContainsSkipWithSynchronousCallback() throws Exception {
        loadActions("00:00-00:09 M\n00:03-00:05 S\n00:04-00:07 S",0);
        VideoInformation.speed=2;
        video(A,1000); assertTrue(black());
        VideoInformation.time=3000; idle(1001);
        assertEquals(7000,VideoInformation.time);
        assertEquals(1,VideoInformation.calls);
        idle(800); assertTrue(black());
        video(A,9000); assertFalse(black());
    }

    @Test public void failuresStayCoveredWithoutRetryLoops() throws Exception {
        for (int failure=0;failure<3;failure++) {
            loadActions("00:00-00:06 S",0);
            VideoInformation.reject=failure==0;
            VideoInformation.crash=failure==1;
            VideoInformation.delayed=failure==2;
            video(A,0); assertTrue(black());
            for(int i=1;i<=5;i++) {video(A,i*1000); idle(1000); assertTrue(black());}
            assertEquals(1,VideoInformation.calls);
            video(A,6000); assertFalse(black());
        }
    }

    @Test public void pauseDisableExternalSeekAndEndOfVideo() throws Exception {
        loadActions("00:00-00:06 S\n00:58-01:05 S",0);
        AddOnApi.state.accept("PAUSED"); video(A,1000);
        assertTrue(black()); assertEquals(0,VideoInformation.calls);
        // A SponsorBlock/user jump away must win over the stale source time.
        Blocker.seek(15000);
        AddOnApi.state.accept("PLAYING"); idle(300);
        assertEquals(0,VideoInformation.calls);
        video(A,15000); assertFalse(black());
        video(A,58000); assertEquals(59000,VideoInformation.requested);
        idle(300); assertTrue(black()); assertEquals(1,VideoInformation.calls);
        Segments.Library l=Blocker.data(a); l.enabled=false; Blocker.save(a,l);
        video(A,3000); assertFalse(black()); assertEquals(1,VideoInformation.calls);
    }

    @Test public void skipOnResumeAndNeverOnLive() throws Exception {
        loadActions("00:00-00:08 S",0);
        VideoInformation.live=true;
        video(A,2000); assertTrue(black()); assertEquals(0,VideoInformation.calls);
        VideoInformation.live=false;
        AddOnApi.state.accept("PAUSED"); idle(100); assertEquals(0,VideoInformation.calls);
        AddOnApi.state.accept("PLAYING"); idle(200);
        assertEquals(8000,VideoInformation.time); assertFalse(black());
    }

    @Test public void mixedListButtonsAndClipboard() throws Exception {
        loadActions("00:01-00:02",0);
        video(B,0);
        Editor.edit(a,A);
        Dialog dialog=ShadowDialog.getLatestDialog();
        EditText field=input(dialog.getWindow().getDecorView());
        field.setText("00:01-00:02\n00:03-00:04 M\n00:05-00:06 S");
        click(dialog,"Passer (S)");
        click(dialog,"Copier");
        android.content.ClipboardManager cb=a.getSystemService(android.content.ClipboardManager.class);
        assertEquals("00:01 - 00:02 S\n00:03 - 00:04 M\n00:05 - 00:06 S",
                cb.getPrimaryClip().getItemAt(0).getText().toString());
        click(dialog,"Personnaliser les passages  ▾");
        click(dialog,"Tout passer");
        assertTrue(field.getText().toString().contains("00:03-00:04 S"));
        click(dialog,"Tout masquer");
        java.util.ArrayList<View> buttons=new java.util.ArrayList<>();
        dialog.getWindow().getDecorView().findViewsWithText(buttons,"00:03 - 00:04, Masquer",
                View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION);
        assertEquals(1,buttons.size());
        buttons.get(0).performClick();
        click(dialog,"Enregistrer");
        Segments value=Blocker.data(a).videos.get(A);
        assertEquals(-1,value.skipTarget(1000));
        assertEquals(4000,value.skipTarget(3000));
        assertEquals(-1,value.skipTarget(5000));
        assertEquals(0,VideoInformation.calls);
    }

    @Test public void paginationAndRepaste() throws Exception {
        video(B,0);
        Editor.edit(a,A);
        Dialog dialog=ShadowDialog.getLatestDialog();
        EditText field=input(dialog.getWindow().getDecorView());
        field.setText("0:01-0:02\n".repeat(9));
        click(dialog,"Personnaliser les passages  ▾");
        click(dialog,"›");
        click(dialog,"Masquer");
        assertEquals(1,field.getText().toString().chars().filter(c->c=='S').count());
        field.setText("0:01-0:02 Z");
        idle(180);
        click(dialog,"Enregistrer");
        assertTrue(dialog.isShowing());
        assertNotNull(field.getError());
        field.setText("0:30-0:40");
        idle(180);
        click(dialog,"Tout passer");
        click(dialog,"Enregistrer");
        assertEquals(40000,Blocker.data(a).videos.get(A).skipTarget(30000));
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void markersFollowBoundsAndSkipWinsOnOverlap() throws Exception {
        loadActions("00:05-00:25 M\n00:15-00:20 S\n00:45-00:55 S\n00:50-00:58 M",10000);
        video(A,30000);
        Bitmap bitmap=Bitmap.createBitmap(760,96,Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(0xFF101010);
        Canvas canvas=new Canvas(bitmap);
        Rect track=new Rect(20,42,740,54);
        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(0xFF565656);
        canvas.drawRoundRect(new RectF(track),6,6,paint);
        paint.setColor(0xFFFF0033);
        canvas.drawRect(20,42,380,54,paint);
        Markers.recordTrack(renderer,track);
        track.setEmpty();
        Markers.drawMarkers(canvas,48);
        canvas.drawCircle(380,48,15,paint);
        snapshot(bitmap,"markers");
        assertEquals(0xFFFF0033,bitmap.getPixel(79,48));
        assertEquals(0xFFA56540,bitmap.getPixel(80,48));
        assertEquals(Markers.MASK,bitmap.getPixel(199,48));
        assertEquals(0xFFA259FF,bitmap.getPixel(200,48));
        assertEquals(Markers.MASK,bitmap.getPixel(260,48));
        assertEquals(0xFFFF0033,bitmap.getPixel(320,48));
        assertEquals(Markers.SKIP,bitmap.getPixel(621,48));
        assertEquals(Markers.MASK,bitmap.getPixel(681,48));
        assertEquals(0xFF101010,bitmap.getPixel(200,54));
        bitmap.eraseColor(Color.TRANSPARENT);
        Markers.drawMarkers(canvas,48);
        assertEquals(0,bitmap.getPixel(200,48)); // stale bounds are never reused
        Markers.recordTrack(renderer,new Rect(0,10,360,15));
        Markers.drawMarkers(canvas,12.5f);
        assertEquals(Markers.SKIP,bitmap.getPixel(90,10));
        assertEquals(Markers.SKIP,bitmap.getPixel(90,14));
        assertEquals(0,bitmap.getPixel(90,9));
        assertEquals(0,bitmap.getPixel(90,15));
        assertEquals(0,VideoInformation.calls);
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void sharedLaneUsesFullTrackAndOnlyOverridesOverlaps() throws Exception {
        loadActions("00:00-00:00.001 M\n00:10-00:30 M\n00:35-00:50 S\n00:59-01:10 S\n01:11-02:00 M",0);
        video(A,32000);
        Bitmap bitmap=Bitmap.createBitmap(760,96,Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(0xFF101010);
        Canvas canvas=new Canvas(bitmap);
        Rect track=new Rect(20,42,740,54);
        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(0xFF565656);
        canvas.drawRect(track,paint);
        paint.setColor(0xFF00D400);
        canvas.drawRect(220,42,560,54,paint);
        Markers.recordTrack(renderer,track);
        Markers.drawSharedMarkers(canvas,45);
        assertEquals(Markers.MASK,bitmap.getPixel(20,42));
        assertEquals(0xFF565656,bitmap.getPixel(21,42));
        assertEquals(0xFF101010,bitmap.getPixel(240,41));
        assertEquals(Markers.MASK,bitmap.getPixel(240,42));
        assertEquals(Markers.MASK,bitmap.getPixel(240,53));
        assertEquals(0xFF101010,bitmap.getPixel(240,54));
        assertEquals(0xFF00D400,bitmap.getPixel(410,53));
        assertEquals(Markers.SKIP,bitmap.getPixel(520,42));
        assertEquals(Markers.SKIP,bitmap.getPixel(520,53));
        assertEquals(Markers.SKIP,bitmap.getPixel(739,53));
        assertEquals(0xFF101010,bitmap.getPixel(740,53));
        assertEquals(0,VideoInformation.calls);
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void markersClearOnDisableVideoSwitchLiveOrMissingDuration() throws Exception {
        loadActions("00:05-00:25 M",0);
        Bitmap bitmap=Bitmap.createBitmap(180,30,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(bitmap);
        Runnable draw = () -> {
            bitmap.eraseColor(0);
            Markers.recordTrack(renderer,new Rect(0,8,180,12));
            Markers.drawMarkers(canvas,10);
        };
        video(A,30000); draw.run(); assertEquals(Markers.MASK,bitmap.getPixel(36,10));
        video(B,30000); draw.run(); assertEquals(0,bitmap.getPixel(36,10));
        video(A,30000); VideoInformation.live=true; draw.run(); assertEquals(0,bitmap.getPixel(36,10));
        VideoInformation.live=false; VideoInformation.length=0; draw.run(); assertEquals(0,bitmap.getPixel(36,10));
        VideoInformation.length=60000;
        Blocker.save(a,new Segments.Library()); draw.run(); assertEquals(0,bitmap.getPixel(36,10));
        loadActions("00:05-00:25 S",0);
        video(A,30000); draw.run(); assertEquals(Markers.SKIP,bitmap.getPixel(36,10));
        Segments.Library l=Blocker.data(a); l.enabled=false; Blocker.save(a,l);
        draw.run(); assertEquals(0,bitmap.getPixel(36,10));
    }

    Bitmap renderMask() throws Exception {
        Bitmap frame=Bitmap.createBitmap(renderer.getWidth(),renderer.getHeight(),Bitmap.Config.ARGB_8888);
        frame.eraseColor(Color.CYAN);
        if (black()) {
            var f=Blocker.class.getDeclaredField("views");
            f.setAccessible(true);
            var cover=(android.graphics.drawable.Drawable)((java.util.Map<?,?>)f.get(null)).get(renderer);
            cover.draw(new Canvas(frame));
        }
        return frame;
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void zonePixelsFollowTimeAndResize() throws Exception {
        loadActions("00:01-00:04 Z(250,250,500,500)\n00:02-00:03 Z(0,0,100,100)\n00:02.5-00:02.8 M",0);
        video(A,1000);
        renderer.layout(0,0,400,200);
        Bitmap frame=renderMask();
        assertEquals(Color.CYAN,frame.getPixel(99,50));
        assertEquals(Color.BLACK,frame.getPixel(100,50));
        assertEquals(Color.BLACK,frame.getPixel(299,149));
        assertEquals(Color.CYAN,frame.getPixel(300,149));
        video(A,2000);
        frame=renderMask();
        assertEquals(Color.BLACK,frame.getPixel(1,1));
        assertEquals(Color.BLACK,frame.getPixel(200,100));
        assertEquals(Color.CYAN,frame.getPixel(60,40));
        video(A,2500);
        assertEquals(Color.BLACK,renderMask().getPixel(60,40));
        video(A,3000);
        renderer.layout(0,0,801,401);
        frame=renderMask();
        assertEquals(Color.CYAN,frame.getPixel(1,1));
        assertEquals(Color.BLACK,frame.getPixel(600,300));
        assertEquals(Color.CYAN,frame.getPixel(601,300));
        video(A,4000);
        assertFalse(black());
        video(A,1250);
        assertTrue(black());
        video(B,1250);
        assertFalse(black());
        assertEquals(0,VideoInformation.calls);
    }

    @Test public void zoneSchedulerRespectsPauseSpeedSeekAndMargin() throws Exception {
        loadActions("00:03-00:06 Z(0,0,200,200)",250);
        VideoInformation.speed=2;
        video(A,1000);
        assertFalse(black());
        VideoInformation.time=2710;
        idle(855);
        assertTrue(black());
        AddOnApi.state.accept("PAUSED"); idle(0);
        assertFalse(black());
        Blocker.seek(3500);
        assertTrue(black());
        VideoInformation.time=3500; idle(200);
        assertTrue(black());
        AddOnApi.state.accept("PLAYING"); idle(0);
        VideoInformation.time=6250; idle(1375);
        assertFalse(black());
        assertEquals(0,VideoInformation.calls);
    }

    private static void drag(View view,float x,float y,float endX,float endY,boolean cancel) {
        for(int action:new int[]{MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE,
                cancel ? MotionEvent.ACTION_CANCEL : MotionEvent.ACTION_UP}) {
            MotionEvent event=MotionEvent.obtain(0,10,action,action==0?x:endX,action==0?y:endY,0);
            assertTrue(view.dispatchTouchEvent(event));
            event.recycle();
        }
    }

    private ZoneEditor board(Dialog dialog) {
        ViewGroup content=dialog.findViewById(android.R.id.content);
        return (ZoneEditor)((ViewGroup)content.getChildAt(0)).getChildAt(0);
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers="fr-rFR-w360dp-h780dp-xhdpi")
    public void gridDrawCancelCopyAndSaveForAnotherCard() throws Exception {
        video(B,3000);
        Editor.edit(a,A);
        Dialog parent=ShadowDialog.getLatestDialog();
        EditText field=input(parent.getWindow().getDecorView());
        field.setText("00:01-00:08 S");
        click(parent,"Personnaliser les passages  ▾");
        click(parent,"Zone"); idle(20);
        Dialog d=ShadowDialog.getLatestDialog();
        click(d,"16:9"); click(d,"9:16");
        View root=(View)board(d).getParent();
        root.measure(View.MeasureSpec.makeMeasureSpec(720,View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1100,View.MeasureSpec.EXACTLY));
        root.layout(0,0,720,1100);
        Bitmap shot=Bitmap.createBitmap(720,1100,Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(shot));
        ZoneEditor edit=board(d);
        drag(edit,60,150,392,482,false);
        drag(edit,230,300,330,400,false);
        drag(edit,490,580,630,620,false);
        drag(edit,260,300,700,770,true);
        root.draw(new Canvas(shot));
        snapshot(shot,"zone-grid");
        click(d,"Valider"); idle(1);
        assertTrue(parent.isShowing());
        Segments.Zone z=Segments.parse(field.getText().toString()).range(0).zone;
        assertNotNull(z);
        assertTrue(z.x>150 && z.y>150 && z.w>600 && z.h>500 && z.w>z.h);
        assertTrue(Blocker.data(a).videos.isEmpty());
        String draft=field.getText().toString();
        click(parent,"Zone"); idle(10);
        d=ShadowDialog.getLatestDialog();
        click(d,"Carré"); click(d,"Annuler"); idle(1);
        assertEquals(draft,field.getText().toString());
        click(parent,"Copier");
        assertTrue(a.getSystemService(android.content.ClipboardManager.class).getPrimaryClip()
                .getItemAt(0).getText().toString().contains(z.toString()));
        click(parent,"Enregistrer");
        assertEquals(z.toString(),Blocker.data(a).videos.get(A).range(0).zone.toString());
        assertFalse(Blocker.data(a).videos.containsKey(B));
        assertFalse(black());
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void editorUsesRendererOriginAndRejectsChangedVideo() throws Exception {
        video(A,4000);
        Editor.edit(a,A);
        Dialog parent=ShadowDialog.getLatestDialog();
        EditText field=input(parent.getWindow().getDecorView());
        field.setText("00:01-00:08");
        click(parent,"Personnaliser les passages  ▾");
        click(parent,"Zone"); idle(20);
        Dialog d=ShadowDialog.getLatestDialog();
        click(d,"↑"); click(d,"↓");
        renderer.layout(40,100,440,300);
        ZoneEditor edit=board(d);
        int[] r=new int[2], e=new int[2];
        renderer.getLocationOnScreen(r); edit.getLocationOnScreen(e);
        int x=r[0]-e[0], y=r[1]-e[1];
        edit.draw(new Canvas(Bitmap.createBitmap(550,600,Bitmap.Config.ARGB_8888)));
        click(d,"Carré");
        drag(edit,x+20,y+20,x+160,y+100,false);
        click(d,"Valider"); idle(1);
        assertEquals("00:01-00:08 Z(50,100,200,400)",field.getText().toString());
        click(parent,"Zone"); idle(20);
        d=ShadowDialog.getLatestDialog();
        video(B,1000);
        click(d,"Valider"); idle(1);
        assertTrue(parent.isShowing());
        assertEquals("00:01-00:08 Z(50,100,200,400)",field.getText().toString());
        click(parent,"Tout passer");
        assertEquals("00:01-00:08 S",field.getText().toString());
    }
}
