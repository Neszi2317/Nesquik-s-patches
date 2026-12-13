package fr.nesquik.visual;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.view.View;
import java.lang.ref.WeakReference;
import app.morphe.extension.youtube.patches.VideoInformation;

/** Main-thread callbacks inside the native seekbar draw. No separate animation or polling. */
public final class Markers {
    static final int MASK = 0xFFA56540;
    static final int SKIP = 0xFFA259FF;
    private static final Paint paint = new Paint();
    private static final Rect track = new Rect();
    private static WeakReference<View> bar = new WeakReference<>(null);

    private Markers() {}

    // Copy the current geometry before YouTube reuses its drawing scratch objects.
    public static void recordTrack(View view, Rect bounds) {
        if (bar.get() != view) bar = new WeakReference<>(view);
        if (bounds == null) track.setEmpty();
        else track.set(bounds);
    }

    static void refresh() {
        View view = bar.get();
        if (view != null) view.postInvalidateOnAnimation();
    }

    public static void drawMarkers(Canvas canvas, float centerY) {
        draw(canvas,centerY,false);
    }

    public static void drawSharedMarkers(Canvas canvas, float centerY) {
        draw(canvas,centerY,true);
    }

    private static void draw(Canvas canvas, float centerY, boolean shared) {
        if (track.isEmpty() || canvas == null) return;
        try {
            Segments list = Blocker.markers();
            if (list == null || VideoInformation.isLiveStream()) return;
            long duration = VideoInformation.getVideoLength();
            if (duration <= 0) return;
            int height = track.height();
            float bottom = centerY + height / 2;
            float top = bottom - height;
            if (shared) {
                // Leave the lower half of SponsorBlock's stripe intact, even at overlaps.
                bottom = top + Math.max(1,height/2);
                top -= Math.max(1,height/4);
            }
            double scale = (double) track.width() / duration;
            // Paint masks first. A nested skip always wins, regardless of input order.
            for (int pass=0; pass<2; ++pass) {
                paint.setColor(pass==0 ? MASK : SKIP);
                for (int i=0; i<list.size(); ++i) {
                    Segments.Range r = list.range(i);
                    if (r.start >= duration) break;
                    if (r.skip != (pass==1)) continue;
                    int left = Math.min(track.right-1,track.left+(int)Math.round(r.start*scale));
                    int right = track.left+(int)Math.round(Math.min(r.end,duration)*scale);
                    canvas.drawRect(left,top,Math.max(left+1,right),bottom,paint);
                }
            }
        } finally {
            // Each invocation needs bounds from the same frame.
            track.setEmpty();
        }
    }
}
