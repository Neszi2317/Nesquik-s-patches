package fr.nesquik.tv;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.*;
import android.view.*;
import android.widget.*;

/** A normalized 16:9 guide. OK switches between moving and resizing. */
final class ZoneEditor extends View {
    interface Result { void accept(Segments.Zone zone); }
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextView label;
    private boolean resizing;
    private int x,y,w,h;
    private AlertDialog box;
    ZoneEditor(Context c,TextView label,Segments.Zone z){
        super(c);
        this.label=label;
        if(z==null)z=new Segments.Zone(300,300,400,400);
        x=z.x;y=z.y;w=z.w;h=z.h;
        setFocusable(true);
        setFocusableInTouchMode(true);
        setOnClickListener(v->{resizing=!resizing;refresh();});
        refresh();
    }
    static void open(Context c,Segments.Zone zone,Result result){
        LinearLayout form=new LinearLayout(c);
        form.setOrientation(LinearLayout.VERTICAL);
        int pad=(int)(16*c.getResources().getDisplayMetrics().density);
        form.setPadding(pad,0,pad,0);
        TextView label=new TextView(c);
        label.setGravity(Gravity.CENTER);
        label.setTextSize(15);
        label.setTextColor(Color.WHITE);
        ZoneEditor guide=new ZoneEditor(c,label,zone);
        form.addView(guide,new LinearLayout.LayoutParams(-1,c.getResources().getDisplayMetrics().heightPixels*39/100));
        form.addView(label);
        guide.box=Editor.panel(c).setTitle("Zone à masquer").setView(form)
                .setPositiveButton("Appliquer",(d,k)->result.accept(guide.value()))
                .setNegativeButton("Annuler",null).create();
        guide.box.setOnKeyListener((d,key,e)->{
            if(key==KeyEvent.KEYCODE_BACK && guide.hasFocus()){
                if(e.getAction()==KeyEvent.ACTION_UP)guide.box.getButton(-1).requestFocus();
                return true;
            }
            return false;
        });
        guide.box.show();
        guide.requestFocus();
    }
    Segments.Zone value(){return new Segments.Zone(x,y,w,h);}
    private static int clamp(int n,int min,int max){return Math.max(min,Math.min(n,max));}
    @Override public boolean onKeyDown(int key,KeyEvent e){
        int step=e.getRepeatCount()>3?25:5;
        int dx=key==KeyEvent.KEYCODE_DPAD_LEFT?-step:key==KeyEvent.KEYCODE_DPAD_RIGHT?step:0;
        int dy=key==KeyEvent.KEYCODE_DPAD_UP?-step:key==KeyEvent.KEYCODE_DPAD_DOWN?step:0;
        if(dx==0 && dy==0)return super.onKeyDown(key,e);
        if(resizing){
            w=clamp(w+dx,1,1000-x);
            h=clamp(h+dy,1,1000-y);
        } else {
            x=clamp(x+dx,0,1000-w);
            y=clamp(y+dy,0,1000-h);
        }
        refresh();
        return true;
    }
    private void refresh(){
        label.setText((resizing?"Taille":"Position")+"   ·   "+value()+"\nFlèches pour régler   ·   OK pour changer de mode\nRetour pour accéder aux boutons");
        invalidate();
    }
    @Override protected void onDraw(Canvas canvas){
        float width=Math.min(getWidth(),getHeight()*16f/9),height=width*9/16;
        canvas.translate((getWidth()-width)/2,(getHeight()-height)/2);
        p.setColor(0xff344452);
        canvas.drawRect(0,0,width,height,p);
        p.setColor(0x4055ffff);
        for(int i=1;i<10;i++){
            canvas.drawLine(i*width/10,0,i*width/10,height,p);
            canvas.drawLine(0,i*height/10,width,i*height/10,p);
        }
        p.setColor(Color.BLACK);
        float l=width*x/1000,t=height*y/1000,r=width*(x+w)/1000,b=height*(y+h)/1000;
        canvas.drawRect(l,t,r,b,p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2);
        p.setColor(resizing?0xffffba79:0xff69e4ce);
        canvas.drawRect(l,t,r,b,p);
        p.setStyle(Paint.Style.FILL);
    }
}
