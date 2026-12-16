package fr.nesquik.tv;

import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import com.google.android.exoplayer2.SimpleExoPlayer;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.PlaybackFragment;
import java.lang.ref.WeakReference;

/** Main-thread callbacks. Only explicit skips request a seek through SmartTube. */
public final class Mask implements Runnable, SharedPreferences.OnSharedPreferenceChangeListener {
    private static WeakReference<Mask> current = new WeakReference<>(null);
    private final Handler main = new Handler(Looper.getMainLooper());
    private final PlaybackFragment owner;
    private final SimpleExoPlayer player;
    private final SharedPreferences prefs;
    private final Curtain cover;
    private final Segments.Window window=new Segments.Window();
    private final Timeline timeline=new Timeline();
    private WeakReference<View> bar=new WeakReference<>(null);
    private long attempted=-1;
    private boolean jumping;
    private String id;
    private Policy policy;
    private long holdUntil;
    private boolean closed;

    static Mask forVideo(String id) {
        Mask m=current.get();
        return m!=null && !m.closed && id!=null && id.equals(m.id) ? m : null;
    }
    boolean valid(){return !closed && current.get()==this && cover.isAttachedToWindow();}
    long position(){return Math.max(0,player.getCurrentPosition());}
    long duration(){return player.getDuration();}
    View surface(){return owner.getSurfaceView();}
    android.app.Activity activity(){
        android.content.Context c=cover.getContext();
        while(c instanceof android.content.ContextWrapper){
            if(c instanceof android.app.Activity)return (android.app.Activity)c;
            android.content.Context base=((android.content.ContextWrapper)c).getBaseContext();
            if(base==c)break;
            c=base;
        }
        return null;
    }

    public static void attach(PlaybackFragment fragment, SimpleExoPlayer player) {
        Mask previous = current.get();
        if (previous != null) previous.close();
        View surface = fragment.getSurfaceView();
        ViewGroup frame = (ViewGroup)surface.getParent();
        ViewGroup root = (ViewGroup)frame.getParent();
        Mask mask = new Mask(fragment,player,root,frame);
        current = new WeakReference<>(mask);
        video(fragment,fragment.getVideo());
    }

    private Mask(PlaybackFragment fragment, SimpleExoPlayer engine, ViewGroup root, ViewGroup frame) {
        owner = fragment;
        player = engine;
        prefs = Store.prefs(root.getContext());
        cover = new Curtain(fragment.getSurfaceView());
        cover.setVisibility(View.INVISIBLE);
        cover.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        cover.setFocusable(false);
        cover.setClickable(false);
        // Keep Leanback's controls above the blackout, including on rotated textures.
        int dockId = root.getResources().getIdentifier("playback_controls_dock","id",root.getResources().getResourcePackageName(frame.getId()));
        int dock = dockId == 0 ? -1 : root.indexOfChild(root.findViewById(dockId));
        int pos = root.indexOfChild(frame);
        root.addView(cover, dock > pos ? dock : pos+1, new ViewGroup.LayoutParams(-1,-1));
        cover.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            public void onViewAttachedToWindow(View v) { run(); }
            public void onViewDetachedFromWindow(View v) { main.removeCallbacks(Mask.this); main.removeCallbacks(skip); }
        });
        prefs.registerOnSharedPreferenceChangeListener(this);
    }

    public static void video(PlaybackFragment fragment, Video video) {
        Mask m = current.get();
        if (m == null || m.owner != fragment) return;
        String next = video == null ? null : video.videoId;
        if (next != null && next.equals(m.id)) return;
        m.id = next;
        m.holdUntil = SystemClock.uptimeMillis()+180;
        m.reload();
    }

    public static void detach(PlaybackFragment fragment) {
        Mask m = current.get();
        if (m != null && m.owner == fragment) m.close();
    }

    private void close() {
        closed = true;
        current.clear();
        main.removeCallbacks(this);
        main.removeCallbacks(skip);
        prefs.unregisterOnSharedPreferenceChangeListener(this);
        if (cover.getParent() instanceof ViewGroup) ((ViewGroup)cover.getParent()).removeView(cover);
    }

    private void reload() {
        policy = Store.load(prefs,id);
        attempted=-1;
        View progress=bar.get();
        if(progress!=null) progress.invalidate();
        run();
    }
    public void onSharedPreferenceChanged(SharedPreferences source, String key) {
        if (!closed && (key == null || key.equals(Store.key(id)) || key.equals("enabled") || key.equals("margin"))) reload();
    }

    public static void event() {
        Mask m = current.get();
        if (m != null && m.policy!=null && m.policy.active()) m.run();
    }

    public static void seek(long target) {
        Mask m = current.get();
        if (m != null && m.policy!=null && m.policy.active() && (m.policy.hide(target) || m.policy.list.hasZone(target,m.policy.margin) || m.cover.getVisibility()==View.VISIBLE)) {
            m.holdUntil = SystemClock.uptimeMillis()+120;
            m.run();
        }
    }

    public static android.graphics.Bitmap thumbnail(android.graphics.Bitmap bitmap) {
        Mask m = current.get();
        return m != null && m.policy!=null && m.policy.active() ? null : bitmap;
    }

    public static void markers(View view,Canvas canvas,RectF track) {
        Mask m=current.get();
        if(m==null || m.closed || m.policy==null || !m.policy.active()) return;
        if(m.bar.get()!=view) m.bar=new WeakReference<>(view);
        m.timeline.draw(canvas,track,m.policy.list,m.player.getDuration(),view.getResources().getDisplayMetrics().density);
    }

    private void jump(){
        if(closed || jumping || !policy.active() || !player.getPlayWhenReady() || player.getPlaybackState()!=3)return;
        long pos=player.getCurrentPosition();
        long target=policy.list.skipTarget(pos);
        long duration=player.getDuration();
        if(target<=pos || target==attempted || duration<=pos)return;
        attempted=target;
        jumping=true;
        try {
            owner.setPositionMs(Math.min(target,duration));
        } catch(IllegalStateException ignored) {
            // A non-seekable or released player keeps the safety mask.
        } finally {
            jumping=false;
        }
        main.removeCallbacks(this);
        main.postDelayed(this,32);
    }

    private final Runnable skip=this::jump;
    public void run() {
        main.removeCallbacks(this);
        main.removeCallbacks(skip);
        if (closed || policy == null) return;
        if (!policy.active()) {
            cover.setVisibility(View.INVISIBLE);
            return;
        }
        long position = player.getCurrentPosition();
        long hold = holdUntil-SystemClock.uptimeMillis();
        int state = player.getPlaybackState();
        // IDLE and BUFFERING can still display the frame from before a seek.
        boolean pending = state == 1 || state == 2;
        window.update(policy.list,position,policy.margin,0);
        boolean hidden = hold > 0 || policy.hide(position);
        if (!pending || hidden || cover.getVisibility()!=View.VISIBLE) cover.display(hidden,window.visible);
        long target=policy.list.skipTarget(position);
        if(target<0 && state==3) attempted=-1;
        if(hold<=0 && state==3 && player.getPlayWhenReady() && target>=0 && attempted!=target && !jumping)
            main.post(skip);
        if (hold > 0) main.postDelayed(this,hold);
        else if (state == 3 && player.getPlayWhenReady())
            main.postDelayed(this,policy.delay(position,player.getPlaybackParameters().speed,window.delay));
    }
}
