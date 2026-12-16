package fr.nesquik.tv;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;

/** Only replace the final rectangle primitive. Measurement, styling and cue timing stay native. */
public final class CaptionCorners {
    private CaptionCorners(){}
    public static void line(Canvas canvas, Rect bounds, Paint paint){
        rounded(canvas,bounds.left,bounds.top,bounds.right,bounds.bottom,paint);
    }
    public static void rounded(Canvas canvas,float l,float t,float r,float b,Paint paint){
        float radius=Math.min((r-l)*.5f,(b-t)*.22f);
        if(radius<=0)return;
        boolean aa=paint.isAntiAlias();
        try {
            if(!aa)paint.setAntiAlias(true);
            canvas.drawRoundRect(l,t,r,b,radius,radius,paint);
        } finally {
            if(!aa)paint.setAntiAlias(false);
        }
    }
}
