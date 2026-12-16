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
    private static final Segments.Window regions = new Segments.Window();
    private static String current = "";
    private static long holdUntil, pendingSeekUntil;
    private static long lastPosition = -1;
    private static int stalledSamples;
    private static long attemptedEnd = -1, externalEnd = -1, externalUntil;
    private static boolean issuingSkip;
    private static long awaitingPosition = -1, awaitingUntil;

    private static void resetSeeks() {
        holdUntil = pendingSeekUntil = externalUntil = 0;
        awaitingPosition = attemptedEnd = externalEnd = lastPosition = -1;
        stalledSamples = 0;
    }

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
        return library;
    }

    static void save(Context context, Segments.Library next) throws JSONException {
        String encoded = next.encode();
        if (encoded.length()>500000) throw new JSONException("MAX");
        prefs(context).edit().putString("backup",encoded).apply();
        if (!next.enabled || library == null || !library.enabled) resetSeeks();
        library = next;
        regions.update(Segments.EMPTY,0,0,0);
        Markers.refresh();
        syncFeed();
        sample();
    }

    static Segments markers() {
        if (!armed()) return null;
        String id = VideoInformation.getLoadedVideoId();
        return id == null ? null : library.videos.get(id);
    }

    private static boolean armed() {
        return library != null && library.enabled && !library.videos.isEmpty();
    }

    // Only the renderer gets a Drawable. No window permission, touch target or sibling above controls.
    private static final class Cover extends ColorDrawable implements View.OnLayoutChangeListener,
            View.OnAttachStateChangeListener {
        boolean shown;
        private final Paint ink = new Paint();
        private Segments.Zone[] zones = Segments.NONE;
        Cover() { super(Color.BLACK); ink.setColor(Color.BLACK); }

        @Override public int getOpacity() {
            return zones.length==0 ? PixelFormat.OPAQUE : PixelFormat.TRANSLUCENT;
        }

        @Override public void draw(Canvas canvas) {
            if (zones.length==0) { super.draw(canvas); return; }
            Rect b=getBounds();
            for (Segments.Zone z : zones) {
                // Round outwards so fractional edge pixels are always covered.
                canvas.drawRect(b.left+z.x*b.width()/1000, b.top+z.y*b.height()/1000,
                        b.left+((z.x+z.w)*b.width()+999)/1000,
                        b.top+((z.y+z.h)*b.height()+999)/1000,ink);
            }
        }

        void show(View view, boolean visible) { show(view,visible,Segments.NONE); }
        void show(View view, boolean visible, Segments.Zone[] next) {
            if (zones != next) {
                zones = next;
                if (shown) invalidateSelf();
            }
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

    static View rendererFor(String id, View root) {
        if (!id.equals(VideoInformation.getLoadedVideoId())) return null;
        View candidate = null;
        for (View v : views.keySet()) {
            if (v.getRootView()!=root || !v.isShown() || !v.isAttachedToWindow()
                    || v.getWidth()<=0 || v.getHeight()<=0) continue;
            if (candidate!=null) return null;
            candidate=v;
        }
        return candidate;
    }

    private static void paint(boolean black) { paint(black,Segments.NONE); }

    private static void paint(boolean full, Segments.Zone[] zones) {
        covered = full || zones.length!=0;
        Segments.Zone[] visible = full ? Segments.NONE : zones;
        views.forEach((v,c) -> { if (v.isAttachedToWindow()) c.show(v,covered,visible); });
    }

    private static void main(Runnable action) {
        if (Looper.myLooper() == MAIN.getLooper()) action.run(); else MAIN.post(action);
    }

    public static void register() {
        AddOnApi.addNewVideoStartedListener(() -> main(() -> {
            current = "";
            paused = false;
            resetSeeks();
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
            if (armed() && !current.equals(id)) {
                protectedVideo = true;
                paint(true);
                resetSeeks();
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
            // A user or SponsorBlock seek takes precedence over a stale source position.
            // Our own synchronous hook must not rearm the same skip.
            if (!issuingSkip && list != null) {
                awaitingPosition = -1;
                externalEnd = list.skipTarget(target);
                externalUntil = SystemClock.uptimeMillis() + 2000;
                attemptedEnd = -1;
            }
            boolean entering = list != null && (list.distance(target,library.margin) < 0 || list.hasZone(target,library.margin));
            pendingSeekUntil = entering ? SystemClock.uptimeMillis() + 2000 : 0;
            if (list != null && (covered || entering)) {
                // A seek can initially report the previous frame. Keep the cover across that window.
                paint(true);
                holdUntil = SystemClock.uptimeMillis() + 180;
            }
            refreshSoon();
        });
    }

    // Called on the main thread after the overlay is armed. The host can report
    // success before moving, return false, or invoke its time/seek hooks inline.
    private static void trySkip(String id, long position, long target, long now) {
        if (target < 0) attemptedEnd = -1;
        if (target == externalEnd) externalUntil = 0;
        if (target < 0 || target == attemptedEnd || paused || now < externalUntil) return;
        long length = VideoInformation.getVideoLength();
        if (length <= 0 || position >= length - 1000 || VideoInformation.isLiveStream()
                || !id.equals(VideoInformation.getLoadedVideoId())) return;
        // Match Morphe's last-second clamp. Never turn a forward skip into a rewind.
        attemptedEnd = target;
        issuingSkip = true;
        try {
            long destination = Math.min(target, length - 1000);
            if (VideoInformation.seekTo(destination)) {
                awaitingPosition = destination;
                awaitingUntil = SystemClock.uptimeMillis() + 2000;
                holdUntil = SystemClock.uptimeMillis() + 180;
                // Schedule a fresh read even if the host has not sent its own callback.
                refreshSoon();
            }
        } catch (RuntimeException failure) {
            Log.w("VisualSegments","Skip unavailable, keeping mask",failure);
        } finally {
            issuingSkip = false;
        }
    }

    // Only one callback outstanding. Normal progress comes from Morphe (~1 Hz).
    // An extra sample is scheduled at the next boundary, adjusted for playback speed.
    private static void sample() {
        MAIN.removeCallbacks(UPDATE);
        if (!armed()) {
            resetSeeks();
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
                resetSeeks();
            }
            Segments list = library.videos.get(id);
            protectedVideo = list != null;
            if (list == null) { resetSeeks(); paint(false); return; }
            long position = VideoInformation.localPlaybackTime();
            if (position < 0) { paint(true); return; }
            long remaining = list.distance(position,library.margin);
            long now = SystemClock.uptimeMillis();
            // The controller can still point to the source during a slow seek.
            // Recheck until the target is observed or the seek appears to have failed.
            if (remaining < 0 || list.hasZone(position,library.margin)) pendingSeekUntil = 0;
            long hold = holdUntil - now;
            // A controller can transiently return zero while preparing the target.
            // Suppress recursive jumps until confirmed, cancelled or timed out.
            if (position >= awaitingPosition || now >= awaitingUntil) awaitingPosition = -1;
            boolean pending = pendingSeekUntil > now || awaitingPosition >= 0;
            stalledSamples = lastPosition == position ? stalledSamples + 1 : 0;
            lastPosition = position;
            float speed = VideoInformation.getPlaybackSpeed();
            if (!(speed > 0 && speed <= 8)) speed = 1;
            // Prepare the canvas one refresh in advance. Never reveal on an estimated position.
            boolean entering = !paused && remaining > 0 && remaining <= 20 * speed;
            regions.update(list,position,library.margin,paused ? 0 : (long)Math.ceil(20*speed));
            paint(pending || hold > 0 || remaining < 0 || entering, regions.visible);
            if (awaitingPosition < 0) trySkip(id,position,list.skipTarget(position),now);
            long delay = paused || remaining == Long.MAX_VALUE ? Long.MAX_VALUE :
                Math.max(24,(long)(Math.abs(remaining)/speed) - (remaining>0 && !entering ? 20 : 0));
            if (!paused && regions.delay!=Long.MAX_VALUE)
                delay = Math.min(delay,Math.max(12,(long)(regions.delay/speed)));
            // A nested jump may begin long before the surrounding mask ends.
            long nextJump = list.untilSkip(position);
            if (!paused && nextJump != Long.MAX_VALUE)
                delay = Math.min(delay, Math.max(12,(long)(nextJump/speed)));
            if (stalledSamples >= 3) delay = Math.max(delay,150);
            if (pending) delay = Math.min(delay,100);
            if (hold > 0) delay = Math.min(delay,hold);
            if (delay < Long.MAX_VALUE && !MAIN.hasCallbacks(UPDATE)) MAIN.postDelayed(UPDATE,delay);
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
