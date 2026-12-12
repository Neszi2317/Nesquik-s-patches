package fr.nesquik.tv;

import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import com.google.android.exoplayer2.SimpleExoPlayer;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.PlaybackFragment;
import java.lang.ref.WeakReference;

/** Main-thread callbacks. No player transport, track, volume or surface mutations. */
public final class Mask implements Runnable, SharedPreferences.OnSharedPreferenceChangeListener {
    private static WeakReference<Mask> current = new WeakReference<>(null);
    private final Handler main = new Handler(Looper.getMainLooper());
    private final PlaybackFragment owner;
    private final SimpleExoPlayer player;
    private final SharedPreferences prefs;
    private final View cover;
    private String id;
    private Policy policy;
    private long holdUntil;
    private boolean closed;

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
        cover = new View(root.getContext());
        cover.setBackgroundColor(Color.BLACK);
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
            public void onViewDetachedFromWindow(View v) { main.removeCallbacks(Mask.this); }
        });
        prefs.registerOnSharedPreferenceChangeListener(this);
    }

    public static void video(PlaybackFragment fragment, Video video) {
        Mask m = current.get();
        if (m == null || m.owner != fragment) return;
        String next = video == null ? null : video.videoId;
        if (next != null && next.equals(m.id)) return;
        m.id = next;
        fr.nesquik.sync.Cloud.pull();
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
        prefs.unregisterOnSharedPreferenceChangeListener(this);
        if (cover.getParent() instanceof ViewGroup) ((ViewGroup)cover.getParent()).removeView(cover);
    }

    private void reload() {
        policy = Store.load(prefs,id);
        run();
    }
    public void onSharedPreferenceChanged(SharedPreferences source, String key) {
        if (!closed && (key == null || key.equals(Store.key(id)) || key.equals("enabled") || key.equals("margin"))) reload();
    }

    public static void event() {
        Mask m = current.get();
        if (m != null && m.policy.active()) m.run();
    }

    public static void seek(long target) {
        Mask m = current.get();
        if (m != null && m.policy.active() && (m.policy.hide(target) || m.cover.getVisibility()==View.VISIBLE)) {
            m.holdUntil = SystemClock.uptimeMillis()+120;
            m.run();
        }
    }

    public static android.graphics.Bitmap thumbnail(android.graphics.Bitmap bitmap) {
        Mask m = current.get();
        return m != null && m.policy.active() ? null : bitmap;
    }

    public void run() {
        main.removeCallbacks(this);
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
        boolean hidden = hold > 0 || (pending && cover.getVisibility()==View.VISIBLE) || policy.hide(position);
        cover.setVisibility(hidden ? View.VISIBLE : View.INVISIBLE);
        if (hold > 0) main.postDelayed(this,hold);
        else if (state == 3 && player.getPlayWhenReady())
            main.postDelayed(this,policy.delay(position,player.getPlaybackParameters().speed));
    }
}
