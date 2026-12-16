package fr.nesquik.visual;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.*;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import java.util.function.Consumer;
import static fr.nesquik.visual.Editor.text;

/** A temporary touch surface. The playback overlay itself never handles input. */
final class ZoneEditor extends View {
    private final Panel panel;
    private final View renderer;
    private final RectF frame = new RectF(), box = new RectF(), original = new RectF();
    private final int[] screen = new int[2], origin = new int[2];
    private final Matrix transform = new Matrix();
    private final RectF scaled = new RectF();
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float radius;
    private final TextView label;
    private Segments.Zone zone;
    private boolean square;
    private int gesture = -1;
    private float downX, downY;
    private float aspect = 16f/9;

    private ZoneEditor(Panel p, View target, Segments.Zone initial) {
        super(p.c);
        panel=p;
        renderer=target;
        zone=initial==null ? new Segments.Zone(250,300,500,400) : initial;
        radius=p.dp(6);
        label=new TextView(p.c);
        label.setGravity(Gravity.CENTER);
        label.setTextSize(13);
        label.setTextColor(Color.WHITE);
        label.setPadding(0,p.dp(4),0,p.dp(6));
        setClickable(true);
        setContentDescription(text(p.c,"Zone à masquer","Area to mask"));
    }

    static void open(Panel p,String id,Segments.Zone initial,Consumer<Segments.Zone> accept) {
        Activity a=p.host;
        View target=Blocker.rendererFor(id,a.getWindow().getDecorView());
        Dialog dialog=new Dialog(a,android.R.style.Theme_Material_NoActionBar);
        Window window=dialog.getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        FrameLayout root=new FrameLayout(p.c);
        ZoneEditor editor=new ZoneEditor(p,target,initial);
        root.addView(editor,new FrameLayout.LayoutParams(-1,-1));

        LinearLayout tools=new LinearLayout(p.c);
        tools.setOrientation(LinearLayout.VERTICAL);
        tools.setPadding(p.dp(8),p.dp(4),p.dp(8),p.dp(8));
        GradientDrawable bg=new GradientDrawable();
        bg.setColor(0xF5181818);
        bg.setCornerRadius(p.dp(20));
        tools.setBackground(bg);
        tools.addView(editor.label);
        LinearLayout controls=new LinearLayout(p.c);
        tools.addView(controls);
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);
        lp.setMargins(p.dp(8),p.dp(8),p.dp(8),p.dp(8));
        root.addView(tools,lp);
        Button cancel=p.pill(text(p.c,"Annuler","Cancel"),false,dialog::dismiss);
        Button shape=p.pill(text(p.c,"Carré","Square"),false,() -> {});
        shape.setOnClickListener(v -> {
            editor.toggleSquare();
            shape.setText(editor.square ? text(p.c,"Libre","Free") : text(p.c,"Carré","Square"));
            shape.setSelected(editor.square);
        });
        Button ok=p.pill(text(p.c,"Valider","Apply"),true,() -> {
            if (target!=null && target!=Blocker.rendererFor(id,a.getWindow().getDecorView())) {
                Toast.makeText(a,text(a,"Le lecteur a changé","Player changed"),Toast.LENGTH_SHORT).show();
                dialog.dismiss();
                return;
            }
            accept.accept(editor.zone);
            dialog.dismiss();
        });
        add(controls,cancel,1.3f,p);
        add(controls,shape,1,p);
        if (target==null) {
            Button ratio=p.pill("16:9",false,() -> {});
            ratio.setOnClickListener(v -> {
                editor.aspect=editor.aspect>1 ? 9f/16 : editor.aspect<1 ? 1 : 16f/9;
                ratio.setText(editor.aspect>1 ? "16:9" : editor.aspect<1 ? "9:16" : "1:1");
                editor.invalidate();
            });
            add(controls,ratio,1,p);
        } else {
            // Let the user uncover the bottom or top edge in full screen.
            Button move=p.pill("↑",false,() -> {});
            move.setContentDescription(text(p.c,"Déplacer les boutons","Move controls"));
            move.setOnClickListener(v -> {
                lp.gravity=lp.gravity==Gravity.BOTTOM ? Gravity.TOP : Gravity.BOTTOM;
                tools.setLayoutParams(lp);
                move.setText(lp.gravity==Gravity.BOTTOM ? "↑" : "↓");
            });
            add(controls,move,0.7f,p);
        }
        add(controls,ok,1.25f,p);
        dialog.setContentView(root);
        window.setLayout(-1,-1);
        View.OnLayoutChangeListener resize=(v,l,t,r,b,ol,ot,or,ob) -> editor.invalidate();
        if (target!=null) target.addOnLayoutChangeListener(resize);
        dialog.setOnDismissListener(d -> {
            if (target!=null) target.removeOnLayoutChangeListener(resize);
            if (!a.isFinishing() && !a.isDestroyed() && p.box.isAttachedToWindow()) p.dialog.show();
        });
        p.dialog.hide();
        dialog.show();
    }

    private static void add(LinearLayout parent,Button b,float weight,Panel p) {
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,-2,weight);
        if (parent.getChildCount()>0) params.setMarginStart(p.dp(5));
        b.setPadding(p.dp(3),p.dp(6),p.dp(3),p.dp(6));
        parent.addView(b,params);
    }

    private void updateFrame() {
        float left, top, width, height;
        if (renderer!=null) {
            renderer.getLocationOnScreen(screen);
            getLocationOnScreen(origin);
            left=screen[0]-origin[0];
            top=screen[1]-origin[1];
            // getLocationOnScreen supplies the translated origin, including window insets.
            // Account for an ancestor scaling the renderer while the player changes size.
            transform.reset();
            renderer.transformMatrixToGlobal(transform);
            scaled.set(0,0,renderer.getWidth(),renderer.getHeight());
            transform.mapRect(scaled);
            width=scaled.width();
            height=scaled.height();
        } else {
            float available=getHeight()-panel.dp(124);
            width=Math.min(getWidth()-panel.dp(28),available*aspect);
            height=width/aspect;
            left=(getWidth()-width)/2;
            top=(available-height)/2+panel.dp(14);
        }
        if (width<=0 || height<=0) { frame.setEmpty(); return; }
        if (left==frame.left && top==frame.top && left+width==frame.right && top+height==frame.bottom) return;
        gesture=-1;
        frame.set(left,top,left+width,top+height);
        box.set(left+width*zone.x/1000,top+height*zone.y/1000,
                left+width*(zone.x+zone.w)/1000,top+height*(zone.y+zone.h)/1000);
        if (square) fitSquare();
        updateLabel();
    }

    private void updateLabel() {
        String help=renderer==null ? text(panel.c,"Grille • Trace ou déplace le cache","Grid • Draw or move the mask")
                : text(panel.c,"Déplace le cache ou tire un coin","Drag the mask or a corner");
        String caption=help+"  ·  "+Math.round(zone.w/10f)+" % × "+Math.round(zone.h/10f)+" %";
        if (!caption.contentEquals(label.getText())) label.setText(caption);
    }

    @Override protected void onDraw(Canvas c) {
        updateFrame();
        if (renderer==null) c.drawColor(0xFF0D0D0D);
        if (frame.isEmpty()) return;
        pen.setStyle(Paint.Style.FILL);
        if (renderer==null) {
            pen.setColor(0xFF262626);
            c.drawRect(frame,pen);
        }
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(panel.dp(1));
        pen.setColor(0x88FFFFFF);
        c.drawRect(frame,pen);
        pen.setColor(0x49FFFFFF);
        for (int i=1;i<=2;i++) {
            float x=frame.left+frame.width()*i/3, y=frame.top+frame.height()*i/3;
            c.drawLine(x,frame.top,x,frame.bottom,pen);
            c.drawLine(frame.left,y,frame.right,y,pen);
        }
        pen.setStyle(Paint.Style.FILL);
        pen.setColor(Color.BLACK);
        c.drawRect(box,pen);
        pen.setStyle(Paint.Style.STROKE);
        pen.setColor(0xFF9DE1D6);
        pen.setStrokeWidth(panel.dp(2));
        c.drawRect(box,pen);
        pen.setStyle(Paint.Style.FILL);
        for (int i=0;i<4;i++) c.drawCircle((i&1)==0 ? box.left : box.right,
                (i&2)==0 ? box.top : box.bottom,radius,pen);
    }

    private static float clamp(float v,float min,float max) { return Math.max(min,Math.min(v,max)); }

    private void fitSquare() {
        float side=Math.min(box.width(),box.height());
        float x=box.centerX()-side/2, y=box.centerY()-side/2;
        box.set(x,y,x+side,y+side);
        remember();
    }

    private void toggleSquare() {
        square=!square;
        if (square && !frame.isEmpty()) fitSquare();
    }

    private void remember() {
        int x=Math.min(999,Math.max(0,Math.round((box.left-frame.left)*1000/frame.width())));
        int y=Math.min(999,Math.max(0,Math.round((box.top-frame.top)*1000/frame.height())));
        int right=Math.min(1000,Math.round((box.right-frame.left)*1000/frame.width()));
        int bottom=Math.min(1000,Math.round((box.bottom-frame.top)*1000/frame.height()));
        zone=new Segments.Zone(x,y,Math.max(1,right-x),Math.max(1,bottom-y));
        updateLabel();
        invalidate();
    }

    @Override public boolean performClick() { super.performClick(); return true; }

    @Override public boolean onTouchEvent(MotionEvent e) {
        updateFrame();
        if (frame.isEmpty()) return false;
        float x=e.getX(), y=e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (!frame.contains(x,y)) return false;
                original.set(box);
                downX=x;
                downY=y;
                float hit=Math.min(panel.dp(22),Math.min(box.width(),box.height())*.38f);
                boolean right=x>box.centerX(), bottom=y>box.centerY();
                boolean corner=Math.abs(x-(right?box.right:box.left))<=hit &&
                        Math.abs(y-(bottom?box.bottom:box.top))<=hit;
                // 0..3 = corner, 4 = translate, 5 = draw from scratch.
                gesture=corner ? (right?1:0)+(bottom?2:0) : box.contains(x,y) ? 4 : 5;
                return true;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_CANCEL:
                if (gesture>=0) { box.set(original); remember(); }
                gesture=-1;
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_MOVE:
                if (gesture<0) return true;
                if (gesture==4) {
                    box.set(original);
                    box.offsetTo(clamp(original.left+x-downX,frame.left,frame.right-original.width()),
                            clamp(original.top+y-downY,frame.top,frame.bottom-original.height()));
                } else {
                    float ax=downX, ay=downY;
                    if (gesture!=5) {
                        ax=(gesture&1)==0 ? original.right : original.left;
                        ay=(gesture&2)==0 ? original.bottom : original.top;
                        x+=((gesture&1)==0 ? original.left : original.right)-downX;
                        y+=((gesture&2)==0 ? original.top : original.bottom)-downY;
                    }
                    x=clamp(x,frame.left,frame.right);
                    y=clamp(y,frame.top,frame.bottom);
                    if (square) {
                        float side=Math.min(Math.abs(x-ax),Math.abs(y-ay));
                        x=ax+Math.copySign(side,x-ax);
                        y=ay+Math.copySign(side,y-ay);
                    }
                    if (Math.abs(x-ax)>=panel.dp(8) && Math.abs(y-ay)>=panel.dp(8)) {
                        box.set(ax,ay,x,y);
                        box.sort();
                    }
                }
                remember();
                if (e.getActionMasked()==MotionEvent.ACTION_UP) { gesture=-1; performClick(); }
                return true;
            default: return true;
        }
    }
}
