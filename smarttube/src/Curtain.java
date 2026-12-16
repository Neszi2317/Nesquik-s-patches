package fr.nesquik.tv;

import android.graphics.*;
import android.view.View;

/** Coordinates are relative to the rendered video, not the controls or the screen. */
final class Curtain extends View {
    private final View renderer;
    private final int[] origin=new int[2], offset=new int[2];
    private final Paint ink=new Paint();
    private Segments.Zone[] zones=Segments.NONE;
    private boolean full;
    private final OnLayoutChangeListener resize=(v,l,t,r,b,ol,ot,or,ob)->invalidate();
    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();
        renderer.addOnLayoutChangeListener(resize);
    }
    @Override protected void onDetachedFromWindow(){
        renderer.removeOnLayoutChangeListener(resize);
        super.onDetachedFromWindow();
    }
    Curtain(View renderer){
        super(renderer.getContext());
        this.renderer=renderer;
        ink.setColor(Color.BLACK);
    }
    void display(boolean blackout,Segments.Zone[] areas){
        if(full!=blackout || zones!=areas) {
            full=blackout;
            zones=areas;
            invalidate();
        }
        setVisibility(full || areas.length>0 ? VISIBLE : INVISIBLE);
    }
    @Override protected void onDraw(Canvas canvas){
        if(full || renderer.getWidth()==0 || renderer.getHeight()==0){
            canvas.drawColor(Color.BLACK);
            return;
        }
        renderer.getLocationInWindow(origin);
        getLocationInWindow(offset);
        float x=origin[0]-offset[0], y=origin[1]-offset[1];
        float w=renderer.getWidth()/1000f,h=renderer.getHeight()/1000f;
        for(Segments.Zone z:zones)
            canvas.drawRect((float)Math.floor(x+z.x*w),(float)Math.floor(y+z.y*h),
                    (float)Math.ceil(x+(z.x+z.w)*w),(float)Math.ceil(y+(z.y+z.h)*h),ink);
    }
}
