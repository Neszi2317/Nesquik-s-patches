package fr.nesquik.visual;

import android.content.*;
import android.graphics.*;
import android.graphics.drawable.ColorDrawable;
import android.os.*;
import android.util.Log;
import android.view.View;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import org.json.JSONException;
import app.morphe.extension.youtube.addon.AddOnApi;
import app.morphe.extension.youtube.patches.LoadVideoPatch.InlinePlaybackInterface;
import app.morphe.extension.youtube.patches.VideoInformation;
import app.morphe.extension.shared.Utils;

public final class Blocker {
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Runnable UPDATE = Blocker::sample;
    private static final WeakHashMap<View,Cover> views = new WeakHashMap<>();
    private static final int FEED_REASON = 0x565342;
    private static WeakReference<InlinePlaybackInterface> feed = new WeakReference<>(null);
    private static boolean feedBlocked;
    private static Segments.Library library;
    private static volatile boolean protectedVideo;
    private static boolean covered, paused;
    private static String current = "";
    private static long holdUntil, pendingSeekUntil;
    private static long lastPosition = -1;
    private static int stalledSamples;

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences("nesquik_visual_v1", Context.MODE_PRIVATE);
    }

    static Segments.Library data(Context context) {
        if (library == null) {
            String saved = prefs(context).getString("backup",null);
            try {
                library = saved == null ? new Segments.Library() : Segments.Library.decode(saved);
            } catch (Exception ex) {
                Log.e("VisualSegments","Cannot read local data",ex);
                throw new IllegalStateException("Local data unreadable",ex);
            }
        }
        fr.nesquik.sync.Cloud.start(context,new Link(context));
        return library;
    }

    static void save(Context context, Segments.Library next) throws JSONException {
        write(context,next);
        fr.nesquik.sync.Cloud.changed();
    }

    static void write(Context context, Segments.Library next) throws JSONException {
        String encoded = next.encode();
        if (encoded.length()>500000) throw new JSONException("MAX");
        prefs(context).edit().putString("backup",encoded).apply();
        library = next;
        syncFeed();
        sample();
    }

    private static boolean armed() {
        return library != null && library.enabled && !library.videos.isEmpty();
    }

    // Only the renderer gets a Drawable. No window permission, touch target or sibling above controls.
    private static final class Cover extends ColorDrawable implements View.OnLayoutChangeListener,
            View.OnAttachStateChangeListener {
        boolean shown;
        Cover() { super(Color.BLACK); }
        void show(View view, boolean visible) {
            if (visible == shown) return;
            if (visible) {
                setBounds(0,0,view.getWidth(),view.getHeight());
                view.getOverlay().add(this);
            } else view.getOverlay().remove(this);
            shown = visible;
            view.invalidate();
        }
        public void onLayoutChange(View view,int l,int t,int r,int b,int ol,int ot,int or,int ob) {
            if (shown) setBounds(0,0,r-l,b-t);
        }
        public void onViewAttachedToWindow(View view) {
            show(view,armed());
            sample();
        }
        public void onViewDetachedFromWindow(View view) { show(view,false); }
    }

    public static void attach(View renderer) {
        if (renderer == null || views.containsKey(renderer)) return;
        Cover cover = new Cover();
        views.put(renderer,cover);
        renderer.addOnLayoutChangeListener(cover);
        renderer.addOnAttachStateChangeListener(cover);
        try {
            data(renderer.getContext());
            cover.show(renderer,armed());
            syncFeed();
            if (renderer.isAttachedToWindow()) sample();
        } catch (RuntimeException ex) {
            cover.show(renderer,true);
            Log.e("VisualSegments","Renderer initialization failed",ex);
        }
    }

    private static void paint(boolean black) {
        covered = black;
        views.forEach((v,c) -> { if (v.isAttachedToWindow()) c.show(v,black); });
    }

    private static void main(Runnable action) {
        if (Looper.myLooper() == MAIN.getLooper()) action.run(); else MAIN.post(action);
    }

    public static void register() {
        AddOnApi.addNewVideoStartedListener(() -> main(() -> {
            current = "";
            paused = false;
            holdUntil = pendingSeekUntil = 0;
            MAIN.removeCallbacks(UPDATE);
            protectedVideo = armed();
            paint(protectedVideo);
            refreshSoon();
        }));
        AddOnApi.addVideoIdListener(Blocker::loading);
        AddOnApi.addVideoTimeListener(ignored -> refreshSoon());
        AddOnApi.addVideoStateListener(state -> main(() -> {
            paused = "PAUSED".equals(String.valueOf(state)) || "ENDED".equals(String.valueOf(state));
            refreshSoon();
        }));
    }

    public static void loading(String id) {
        main(() -> {
            fr.nesquik.sync.Cloud.pull();
            if (armed() && !current.equals(id)) {
                protectedVideo = true;
                paint(true);
                holdUntil = pendingSeekUntil = 0;
            }
            // Both the ID event and the speed hook can precede the host's field write.
            refreshSoon();
        });
    }

    public static void refreshSoon() {
        MAIN.removeCallbacks(UPDATE);
        MAIN.post(UPDATE);
    }

    public static void seek(long target) {
        main(() -> {
            if (!armed()) return;
            Segments list = library.videos.get(VideoInformation.getLoadedVideoId());
            boolean entering = list != null && list.distance(target,library.margin) < 0;
            pendingSeekUntil = entering ? SystemClock.uptimeMillis() + 2000 : 0;
            if (list != null && (covered || entering)) {
                // A seek can initially report the previous frame. Keep the cover across that window.
                paint(true);
                holdUntil = SystemClock.uptimeMillis() + 180;
            }
            refreshSoon();
        });
    }

    // Only one callback outstanding. Normal progress comes from Morphe (~1 Hz).
    // An extra sample is scheduled at the next boundary, adjusted for playback speed.
    private static void sample() {
        MAIN.removeCallbacks(UPDATE);
        if (!armed()) {
            holdUntil = pendingSeekUntil = 0;
            protectedVideo = false;
            paint(false);
            return;
        }
        try {
            String id = VideoInformation.getLoadedVideoId();
            if (!Segments.valid(id)) {
                current = "";
                protectedVideo = true;
                paint(true);
                return;
            }
            if (!current.equals(id)) {
                current = id;
                holdUntil = pendingSeekUntil = 0;
            }
            Segments list = library.videos.get(id);
            protectedVideo = list != null;
            if (list == null) { paint(false); return; }
            long position = VideoInformation.localPlaybackTime();
            if (position < 0) { paint(true); return; }
            long remaining = list.distance(position,library.margin);
            long now = SystemClock.uptimeMillis();
            // The controller can still point to the source during a slow seek.
            // Recheck until the target is observed or the seek appears to have failed.
            if (remaining < 0) pendingSeekUntil = 0;
            long hold = holdUntil - now;
            boolean pending = pendingSeekUntil > now;
            stalledSamples = lastPosition == position ? stalledSamples + 1 : 0;
            lastPosition = position;
            float speed = VideoInformation.getPlaybackSpeed();
            if (!(speed > 0 && speed <= 8)) speed = 1;
            // Prepare the canvas one refresh in advance. Never reveal on an estimated position.
            boolean entering = !paused && remaining > 0 && remaining <= 20 * speed;
            paint(pending || hold > 0 || remaining < 0 || entering);
            long delay = paused || remaining == Long.MAX_VALUE ? Long.MAX_VALUE :
                Math.max(24,(long)(Math.abs(remaining)/speed) - (remaining>0 && !entering ? 20 : 0));
            if (stalledSamples >= 3) delay = Math.max(delay,150);
            if (pending) delay = Math.min(delay,100);
            if (hold > 0) delay = Math.min(delay,hold);
            if (delay < Long.MAX_VALUE) MAIN.postDelayed(UPDATE,delay);
        } catch (RuntimeException ex) {
            protectedVideo = true;
            paint(true);
            Log.w("VisualSegments","Waiting for local playback");
        }
    }

    public static boolean guardPreview() { return protectedVideo; }
    public static Bitmap preview(Bitmap original) { return protectedVideo ? null : original; }

    // Feed autoplay uses a separate renderer with no trustworthy frame ID. Use a distinct,
    // reversible reason alongside Morphe's own short-lived playback blocks.
    public static void inline(InlinePlaybackInterface controller) {
        main(() -> {
            if (feed.get() != controller) {
                feed = new WeakReference<>(controller);
                feedBlocked = false;
            }
            Context context = Utils.getContext();
            if (context != null) data(context);
            syncFeed();
        });
    }

    private static void syncFeed() {
        InlinePlaybackInterface controller = feed.get();
        if (controller == null || feedBlocked == armed()) return;
        try {
            if (armed()) controller.patch_blockInlinePlayback(FEED_REASON);
            else controller.patch_unblockInlinePlayback(FEED_REASON);
            feedBlocked = armed();
        } catch (RuntimeException ex) {
            Log.w("VisualSegments","Feed playback control unavailable",ex);
        }
    }
}
