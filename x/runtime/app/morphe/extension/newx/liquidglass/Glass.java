package app.morphe.extension.newx.liquidglass;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.RenderEffect;
import android.os.Build;
import android.util.Log;
import android.view.View;
import app.morphe.extension.shared.Utils;
import java.util.List;
import java.lang.ref.WeakReference;
import kotlin.jvm.functions.Function1;

/** Compose draw boundary for X. Never retains the activity, Canvas or content layer. */
public final class Glass implements Function1<Object,Object> {
    static final String STORE="nesquik_x_glass_1";
    static final class Config {
        final boolean bar, top, animate, lite, lens, rtl;
        final int blur, bend, shine, transparency, chroma, power;
        final float density;
        Config(Context c) {
            SharedPreferences p=c.getSharedPreferences(STORE,0);
            boolean on=p.getBoolean("on",true);
            bar=on && p.getBoolean("bar",true);
            top=on && p.getBoolean("top",false);
            lite=p.getBoolean("lite",false);
            lens=p.getBoolean("lens",true);
            animate=p.getBoolean("motion",true) && android.animation.ValueAnimator.areAnimatorsEnabled();
            blur=p.getInt("blur",2);
            power=p.getInt("power",90);
            chroma=p.getInt("chroma",85);
            bend=p.getInt("bend",90);
            shine=p.getInt("shine",92);
            transparency=p.getInt("clear",80);
            density=c.getResources().getDisplayMetrics().density;
            rtl=c.getResources().getConfiguration().getLayoutDirection()==View.LAYOUT_DIRECTION_RTL;
        }
    }
    private static volatile Config config;
    private static volatile boolean failed;
    private static Config config() {
        Config c=config;
        if(c==null && !failed && Build.VERSION.SDK_INT>=33) {
            try {
                Context ctx=Utils.getContext();
                if(ctx!=null) config=c=new Config(ctx);
            } catch (RuntimeException | LinkageError error) { fail(error); }
        }
        return c;
    }
    private static void fail(Throwable t) {
        failed=true;
        Log.w("NesquikGlass","Using X renderer",t);
    }
    public static boolean bottom(boolean original) {
        Config c=config();
        return c!=null && c.bar || original;
    }
    public static boolean top(boolean original) {
        Config c=config();
        return c!=null && c.top || original;
    }

    private static final ThreadLocal<Glass> pending=new ThreadLocal<>();
    private static final ThreadLocal<Glass> drawing=new ThreadLocal<>();
    private final Config options;
    private final int index, count;
    private Object animation, expansion, scaleState;
    private float lift;

    // Identity of this bar's Compose spring only. Never keep a pointer event or a view.
    private static final ThreadLocal<Contact> contact=new ThreadLocal<>();
    private static final class Contact extends WeakReference<Object> {
        final int tab;
        boolean moved, engaged;
        Contact(Object spring,int tab) { super(spring); this.tab=tab; }
    }

    public static void finger(Object spring,int tab) {
        Config c=config;
        if(!failed && c!=null && c.lens && c.bar && !c.lite && c.animate && c.power>0)
            contact.set(new Contact(spring,tab));
    }
    public static void pressure(Object state) {
        Glass bar=pending.get();
        if(bar!=null) bar.scaleState=state;
    }
    private static final ThreadLocal<LiquidGlassEngine> engines=new ThreadLocal<>();
    private boolean changed=true;
    private float openness=1;
    private boolean composing, light;
    private float position;


    private Glass(Config c,int selected,int tabs) { options=c; index=selected; count=tabs; }

    public static void selection(List<?> tabs,int selected) {
        Config c=config();
        if (c!=null && c.bar && !c.lite && !failed) pending.set(new Glass(c,selected,tabs.size()));
        else pending.remove();
    }
    public static void bind(Object state) {
        Glass bar=pending.get();
        if(bar!=null) bar.animation=state;
    }
    public static void track(Object expanded) {
        Glass bar=pending.get();
        if(bar!=null) bar.expansion=expanded;
    }
    public static void enter() {
        Glass bar=pending.get();
        if(bar!=null) bar.composing=true;
    }
    public static void leave() { pending.remove(); }
    public static boolean lean(boolean original) {
        Glass bar=pending.get();
        return bar!=null && bar.composing ? false : original;
    }
    public static Object attach(Object modifier, boolean isLight) {
        Glass bar=pending.get();
        if(bar==null || !bar.composing || failed) return modifier;
        bar.light=isLight;
        try { return decorate(modifier,bar); }
        catch(RuntimeException | LinkageError e) { fail(e); return modifier; }
    }

    @Override public Object invoke(Object scope) {
        Glass previous=drawing.get();
        float previousIndex=position, previousOpen=openness;
        position=options.lens ? index : -1;
        if(!failed && options.lens && expansion!=null) {
            try {
                float value=((Number) expanded(expansion)).floatValue();
                if(Float.isFinite(value)) openness=Math.max(0,Math.min(1,value));
            } catch(RuntimeException | LinkageError e) { expansion=null; }
        }
        if(!failed && options.lens && options.animate && index>=0 && animation!=null) {
            try {
                // A snapshot read in draw observes X's spring, including interrupted transitions.
                float value=((Number) animatedIndex(animation)).floatValue();
                if(Float.isFinite(value)) position=Math.max(0,Math.min(count-1,value));
            } catch(RuntimeException | LinkageError e) { animation=null; }
        }
        float previousLift=lift;
        lift=0;
        if(!failed && options.lens && options.animate && options.power>0 && index>=0 && animation!=null) {
            try {
                Object spring=liftSpring(animation);
                float rise=((Number) springValue(spring)).floatValue();
                float scale=scaleState==null?1:((Number) pressScale(scaleState)).floatValue();
                float motion=2*Math.abs(position-Math.round(position));
                lift=Optics.lift(scale,rise,motion);
                Contact touch=contact.get();
                if(touch!=null && touch.get()==spring && touch.tab>=0 && touch.tab<count) {
                    // Samsung lifts in place until release. Aim at the touched slot immediately,
                    // then hand position back to the app's animated index on drag.
                    if(Math.abs(position-index)>.035f && index!=touch.tab) touch.moved=true;
                    if(!touch.moved && lift>.015f) {
                        float weight=Optics.normalized(Math.max(rise,(scale-1f)/.0393f)*1.6f);
                        position+=(touch.tab-position)*weight;
                    }
                    // Compose may draw once before the press spring starts.
                    if(lift>.015f) touch.engaged=true;
                    else if(touch.engaged) contact.remove();
                }
            } catch(RuntimeException | LinkageError e) { lift=0; }
        }
        changed |= position!=previousIndex || openness!=previousOpen || previousLift!=lift;
        drawing.set(this);
        try { draw(scope); }
        finally { if(previous==null) drawing.remove(); else drawing.set(previous); }
        return null; // Compose's draw node discards Function1.invoke's result.
    }

    public static boolean refresh(boolean original) {
        // Reuse X's source, but refresh its retained optical layer as the lens moves.
        Glass bar=drawing.get();
        return original || (!failed && bar!=null && bar.changed);
    }
    public static RenderEffect optical(Object params,RenderEffect original) {
        Glass bar=drawing.get();
        if(bar==null || failed || original==null) return original;
        try {
            RenderEffect result=coordinates(params);
            return result!=null ? result : original;
        } catch(RuntimeException | LinkageError | OutOfMemoryError error) {
            fail(error);
            return original;
        }
    }
    public static RenderEffect shade(long sample,long origin,long size,float scale) {
        Glass b=drawing.get();
        Config c=b.options;
        float density=c.density*scale;
        float[] values=Optics.values(sample,origin,size,density,b.light,b.count,b.position,c.rtl,
                c.bend,c.shine,c.transparency,b.openness);
        if(values==null) return null;
        LiquidGlassEngine engine=engines.get();
        if(engine==null) engines.set(engine=new LiquidGlassEngine());
        float[] droplet=engine.canLift()?Optics.droplet(values,b.lift,c.chroma,c.power):null;
        RenderEffect result=engine.effect(values,droplet,Math.min(50,c.blur*density));
        b.changed=false;
        return result;
    }

    // Replaced at patch time with resolved typed DEX calls. No reflection at frame time.
    public static Object decorate(Object modifier,Object callback) { return modifier; }
    public static void draw(Object scope) { throw new UnsupportedOperationException(); }
    public static Object liftSpring(Object state) { return null; }
    public static Object springValue(Object spring) { return null; }
    public static Object pressScale(Object state) { return null; }
    public static Object expanded(Object state) { return null; }
    public static Object animatedIndex(Object state) { return null; }
    public static RenderEffect coordinates(Object params) { return null; }
}
