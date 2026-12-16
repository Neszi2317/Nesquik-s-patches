package fr.nesquik.tv;

import android.graphics.*;

final class Timeline {
    static final int MASK=0xffa56540, SKIP=0xffa259ff;
    private final Paint paint=new Paint();
    // Draw only the lower strip. SponsorBlock's own layer remains visible above it.
    void draw(Canvas canvas, RectF track, Segments list, long duration, float density) {
        if(duration<=0 || track.isEmpty())return;
        float top=track.bottom-Math.min(track.height(),Math.max(density,track.height()*.65f));
        for(int pass=0;pass<2;pass++) {
            paint.setColor(pass==0 ? MASK : SKIP);
            for(int i=0;i<list.size();i++) {
                Segments.Range r=list.range(i);
                if(r.start>=duration)break;
                if(r.skip!=(pass==1))continue;
                float left=track.left+track.width()*r.start/duration;
                float right=track.left+track.width()*Math.min(duration,r.end)/duration;
                float min=Math.max(2,2*density);
                if(right-left<min){
                    left=Math.max(track.left,Math.min(track.right-min,(right+left-min)/2));
                    right=Math.min(track.right,left+min);
                }
                canvas.drawRect(left,top,right,track.bottom,paint);
            }
        }
    }
}
