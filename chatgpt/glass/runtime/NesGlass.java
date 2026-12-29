import android.animation.ValueAnimator;
import android.content.res.Configuration;
import android.graphics.*;
import android.os.Build;

import android.view.*;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.WeakHashMap;
import kotlin.jvm.functions.Function1;

/** Draw-with-content modifier. All operations run on the host's UI thread. */
public final class NesGlass implements Function1<Object,Object> {
    static final int TOP=0, NAV=1, INPUT=2, SIDE=3, DOT=4, MENU=5;
    static final int ICON=0, PILL=1, FIELD=2, POPUP=3, NAME=4;
    final int kind;
    final int group;
    final NesMotion move=new NesMotion();
    Board board;
    View owner;
    gu50 node;
    float x,y,w,h,dp,fx,fy;
    RenderNode original;
    RenderNode cached;
    int cachedPrefs;
    float cachedWidth,cachedHeight,cachedDensity;
    boolean cachedNight;
    boolean usable, rtl, measured;
    Object active;
    Object[] destinations;
    float[] centers;
    float cy, pitch, iconHeight;
    int pending=-1;
    float grace;
    boolean dirty;
    int seen;
    Function1<Object,Object> navigate;
    NesGlass(int g){this(g,ICON);}
    NesGlass(int g,int k){group=g;kind=k;move.select(0,true);}

    private static a3q0 surface(a3q0 mod,int g,int k){
        return Build.VERSION.SDK_INT<33?mod:dmo1.o(mod,new NesGlass(g,k));
    }
    public static a3q0 composer(a3q0 m){return surface(m,INPUT,FIELD);}
    public static a3q0 dotComposer(a3q0 m){return surface(m,DOT,FIELD);}
    public static a3q0 dotButton(a3q0 m){return surface(m,DOT,ICON);}
    public static a3q0 dotName(a3q0 m){return surface(m,DOT,NAME);}
    public static a3q0 popup(a3q0 m){return surface(m,MENU,POPUP);}
    public static a3q0 topControl(a3q0 m){return surface(m,TOP,ICON);}
    public static a3q0 topPill(a3q0 m){return surface(m,TOP,PILL);}

    // Only named controls and bounded popup cards. Never intercept lists or project views.
    static NesGlass match(String name){
        switch(name){
            case "ConversationTopBarIconButton": case "ConversationTopBarVoiceButton":
            case "ConversationTopBarNewChatButton": case "MainTabSidebarMenuButton":
            case "TopBarNavButton": case "TopBarButton": case "TopBarUpgradeButton":
            case "VoiceModeTopAppBarMicButton": case "VoiceModeTopAppBarVideoButton":
            case "VoiceModeTopAppBarInCallSettingsButton": case "VoiceModeSidebarMenuButton":
            case "IntegratedVoiceCloseButton": case "VoiceFilledIconButton":
            case "TemporaryChatActionsMenuButton": case "ScrollToBottomButton":
                return new NesGlass(TOP);
            case "ComposerButton": case "ComposerIconButton": case "SendButton":
            case "DictationIconButtonImpl": case "ComposerSubmitButton": case "ComposerAttachmentsButtonImpl":
            case "ModularComposerAttachmentsButton": case "DictationButton":
            case "DictationSimpleStopButton": case "VoiceActionMicButton": case "SendButtonSurface":
                return new NesGlass(INPUT);
            case "SidebarFloatingNewChatButton": case "SidebarAccountButton":
                return new NesGlass(SIDE);
            case "DotsHeaderComputerIcon": case "DotsCustomizationButton": case "DotsPausedButton":
            case "SimpleDotPauseControl": case "DotAssistantCallAnswerImpl":
            case "SimpleDotAttachmentButton":return new NesGlass(DOT);
            case "LockedModelPickerTrigger": case "ModelPickerSpeedButton":
            case "ConversationTitleMenuButton":return new NesGlass(TOP,PILL);
            case "ModelPickerSliderPopupLayout":
            case "ComposerToolsMenuContainer": case "DotsReactionPicker":return new NesGlass(MENU,POPUP);
            default:return null;
        }
    }

    public static a3q0 decorate(a3q0 current,String tag){
        if(Build.VERSION.SDK_INT<33 || tag==null) return current;
        NesGlass g=match(tag);
        return g==null?current:dmo1.o(current,g);
    }

    public static NesGlass tabs(Object selected,ArrayList<?> items,Object unused,Function1<Object,Object> action){
        if(Build.VERSION.SDK_INT<33||selected==null||action==null||items==null||items.size()<2||items.size()>12)return null;
        NesGlass g=new NesGlass(NAV);
        g.centers=new float[items.size()];
        g.active=selected;g.navigate=action;g.destinations=new Object[items.size()];
        for(int i=0;i<items.size();i++){
            Object item=items.get(i);
            if(!(item instanceof cwm0))return null;
            g.destinations[i]=((cwm0)item).a;
        }
        return g.selected()<0?null:g;
    }
    public static a3q0 install(a3q0 mod,NesGlass g){return g==null?mod:dmo1.o(mod,g);}
    int selected(){
        for(int i=0;i<destinations.length;i++) if(active.equals(destinations[i]))return i;
        return -1;
    }
    // Called inside the row recording, at the exact native indicator draw site.
    // Use the same coordinates and per-tab dimensions as the app, even for cached icons.
    public static boolean marker(vqw0 nativeMarker,qji0 scope){
        try{
            if(Build.VERSION.SDK_INT<33 || scope.b!=nativeMarker || !nativeMarker.n)return false;
            Board board=Board.boards.get(umh0.X(nativeMarker));
            NesGlass g=board==null?null:board.drawing;
            if(g==null||g.group!=NAV||g.measured||nativeMarker.o==null||
                ((z2q0)g.node).h!=nativeMarker.h)return false;
            tii0 row=nativeMarker.q;
            tii0[] items=nativeMarker.o.b;
            if(row==null||!row.f()||items==null||items.length!=g.centers.length)return false;
            for(tii0 item:items){
                if(item==null||!item.f())return false;
                long pos=row.m(item,0L),size=item.e();
                float cx=Float.intBitsToFloat((int)(pos>>32))+(int)(size>>32)*.5f;
                float cy=Float.intBitsToFloat((int)pos)+(int)size*.5f;
                if(!g.measure(cx,cy,(int)(size>>32),(int)size))return false;
            }
            if(!g.layout())return false;
            // Subscribe to native redraws, but do not use a transient animation
            // sample as a destination. uwm0.b lights each glyph by comparing
            // its cwm0.a to p0. A cancelled pager can leave the float between tabs.
            nativeMarker.o.a.invoke();
            g.measured=true;
            board.register(g);
            if(!board.options.enabled[NAV])return false;
            g.effect();
            g.usable=true;
            return true;
        }catch(RuntimeException | LinkageError stale){return false;}
    }
    float center(int index){return centers[rtl?centers.length-1-index:index];}
    float target(){return center(selected());}
    void settle(boolean jump){
        pending=-1;grace=0;
        move.velocity=0;
        if(measured)move.select(target(),jump);
        dirty=true;
    }
    int nearest(float px){
        int best=0;
        for(int i=1;i<centers.length;i++)if(Math.abs(center(i)-px)<Math.abs(center(best)-px))best=i;
        return best;
    }
    boolean measure(float cx,float mid,int width,int height){
        if(seen>=centers.length||!Float.isFinite(cx+mid)||cx<0||cx>w||mid<0||mid>h||
            height<18*dp||height>64*dp||width<24*dp||seen>0&&Math.abs(mid-cy)>dp)return false;
        centers[seen++]=cx;cy=mid;iconHeight=height;
        return true;
    }
    boolean layout(){
        if(seen!=centers.length)return false;
        // xqw0.b is indexed by destination. Do not lose that association by sorting.
        rtl=centers[0]>centers[seen-1];
        if(rtl)for(int i=0;i<seen/2;i++){
            float v=centers[i];centers[i]=centers[seen-1-i];centers[seen-1-i]=v;
        }
        pitch=Float.MAX_VALUE;
        for(int i=1;i<seen;i++)pitch=Math.min(pitch,centers[i]-centers[i-1]);

        return pitch>=30*dp && Math.min(cy,h-cy)>=16*dp &&
            Math.min(centers[0],w-centers[seen-1])>=12*dp;
    }
    boolean attached(){return node instanceof z2q0 && ((z2q0)node).n && ((z2q0)node).h!=null;}
    void locate(){
        long pos=((z2q0)node).h.U(0L);
        x=Float.intBitsToFloat((int)(pos>>32)); y=Float.intBitsToFloat((int)pos);
    }
    boolean hit(float a,float b){
        if(!attached())return false;
        try{locate();}catch(RuntimeException | LinkageError stale){return false;}
        if(group==NAV)return measured && seen==centers.length && a>=x+centers[0]-pitch/2 &&
            a<x+centers[seen-1]+pitch/2 && Math.abs(b-y-cy)<Math.min(28*dp,Math.min(cy,h-cy));
        return usable && a>=x && b>=y && a<x+w && b<y+h;
    }
    boolean bind(qji0 scope){
        if(node!=null && node!=scope.b){
            if(attached())return false; // a shared modifier must never reuse a live display list
            original=null;
        }
        if(board!=null&&board.drawing==this)return false;
        usable=measured=false;
        node=scope.b;
        if(!attached())return false;
        owner=umh0.X(node);
        if(!owner.isAttachedToWindow())return false;
        board=Board.of(owner);
        dp=owner.getResources().getDisplayMetrics().density;
        long size=scope.n();
        w=Float.intBitsToFloat((int)(size>>32));h=Float.intBitsToFloat((int)size);
        locate();
        if(!Float.isFinite(x+y+w+h+dp)||dp<=0||w<=0||h<=0||w>4096||h>4096)return false;
        if(board.drawing!=null||board.failed)return false;
        if(group!=NAV && (x+w<=0 || y+h<=0 || x>=owner.getWidth() || y>=owner.getHeight()))return false;
        if(group==NAV)return w>h*1.35f&&h>=32*dp&&h<=104*dp&&w<=1000*dp;
        if(!board.options.enabled[group])return false;
        float width=w/dp,height=h/dp;
        switch(kind){
            case FIELD:return width>=138 && width<=850 && height>=36 && height<=202 && width>height*1.1f;
            case NAME:return width>=36 && width<=130 && height>=24 && height<=48 && width>=height;
            case PILL:return width>=40 && width<=265 && height>=30 && height<=58 && width>=height;
            case POPUP:return width>=104 && width<=440 && height>=38 && height<=560 && width*height<=180000;
            default:return Math.min(width,height)>=30 && Math.max(width,height)<=60 && Math.abs(width-height)<=3;
        }
    }
    @Override public Object invoke(Object o){
        qji0 scope=(qji0)o;
        e33 holder=null;
        RecordingCanvas recording=null;
        try{
            if(bind(scope)){
                n3h wrapper=scope.U0().a();
                if(wrapper instanceof e33 && ((e33)wrapper).a.isHardwareAccelerated()){
                    holder=(e33)wrapper;
                    if(group!=NAV)board.register(this);
                    if(original==null)original=new RenderNode("Nesquik local");
                    original.setPosition(0,0,(int)Math.ceil(w),(int)Math.ceil(h));
                    if(group==NAV)original.setRenderEffect(null);
                    recording=original.beginRecording();
                }
            }
        }catch(RuntimeException | LinkageError unavailable){usable=false;}
        if(recording==null){
            if(group==NAV&&board!=null&&board.contact.get()==this)board.abandon();
            scope.a();return eah1.a;
        }
        Canvas out=holder.a;
        board.drawing=this;
        seen=0;
        holder.a=recording;
        try{
            scope.a(); // Exactly once. App errors propagate after restoring Compose state.
        }finally{
            holder.a=out;board.drawing=null;
            original.endRecording();
        }
        if(group==NAV&&!measured&&board.contact.get()==this)board.abandon();
        if(group!=NAV){
            try{effect();usable=true;}catch(RuntimeException | LinkageError unavailable){usable=false;cached=null;clearBackdrop();original.setRenderEffect(null);}
        }
        out.drawRenderNode(original);
        return eah1.a;
    }
    // Public in Android 37.2. Resolve once against the actual platform, including
    // devices running the same major SDK without this graphics method.
    static java.lang.reflect.Method backdropMethod(){
        if(Build.VERSION.SDK_INT<37)return null;
        try{return RenderNode.class.getMethod("setBackdropRenderEffect",RenderEffect.class);}
        catch(ReflectiveOperationException | RuntimeException | LinkageError unavailable){return null;}
    }
    static final java.lang.reflect.Method BACKDROP=backdropMethod();
    boolean backdropFailed,hasBackdrop;
    void clearBackdrop(){
        if(!hasBackdrop)return;
        try{BACKDROP.invoke(original,(Object)null);}
        catch(ReflectiveOperationException | RuntimeException | LinkageError ignored){}
        hasBackdrop=false;
    }
    float radius(){
        if(kind==POPUP)return Math.min(Math.min(w,h)*.5f,22*dp);
        if(kind==FIELD)return Math.min(h*.5f,27*dp);
        return Math.min(w,h)*.5f;
    }
    void effect(){
        NesOptions o=board.options;
        RuntimeShader s=board.shader();
        boolean night=(owner.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
        boolean nav=group==NAV;
        float lift=NesMotion.clamp(move.lift,0,1.12f);
        // Input pixels are live. Reuse the compiled filters while text or messages
        // change but the surface dimensions and optical parameters stay the same.
        boolean idle=!nav&&!move.pressed&&lift==0;
        int prefs=java.util.Arrays.hashCode(o.value);
        if(idle && cached==original && w==cachedWidth && h==cachedHeight && dp==cachedDensity &&
            night==cachedNight && prefs==cachedPrefs)return;
        cached=null;
        float radius=nav?Math.min(Math.min(cy,h-cy)-dp,Math.min(iconHeight*.56f,22*dp)):h/2;
        float half=nav?Math.min(pitch*.39f,Math.min(centers[0],w-centers[seen-1])-dp):w/2;
        s.setFloatUniform("extent",w,h);
        s.setFloatUniform("focus",fx,fy);
        s.setFloatUniform("optic",o.p(0),o.p(1),o.p(2),o.p(3));
        s.setFloatUniform("surface",o.p(4)*4*dp,o.p(5),o.p(6),night?1f:0f);
        s.setFloatUniform("motion",lift,NesMotion.clamp(move.velocity/(dp*900),-1,1),
            nav?NesMotion.clamp(move.x,centers[0],centers[seen-1]):w/2,nav?cy:h/2);
        if(!nav && BACKDROP!=null && !backdropFailed && kind!=POPUP){
            try{
                s.setFloatUniform("shape",half,radius(),dp,-1f);
                BACKDROP.invoke(original,RenderEffect.createRuntimeShaderEffect(s,"layer"));
                hasBackdrop=true;
            }catch(ReflectiveOperationException | RuntimeException | LinkageError ex){
                clearBackdrop();backdropFailed=true;
            }
        }
        s.setFloatUniform("shape",half,nav?radius:radius(),dp,nav?1f:kind==ICON?0f:kind==POPUP?3f:2f);
        original.setRenderEffect(RenderEffect.createRuntimeShaderEffect(s,"layer"));
        if(idle){
            cached=original;cachedWidth=w;cachedHeight=h;cachedDensity=dp;
            cachedNight=night;cachedPrefs=prefs;
        }
    }
    void refresh(){
        if(!attached())return;
        try{ykh.E(node);}catch(RuntimeException | LinkageError stale){usable=false;}
    }
    public static boolean touch(View host,MotionEvent event){
        if(Build.VERSION.SDK_INT<33)return false;
        Board b=Board.boards.get(host);
        if(b==null || event==null || !host.isAttachedToWindow())return false;
        try{return b.touch(host,event);}
        catch(RuntimeException | LinkageError stale){
            boolean consume=b.captured;
            b.reset();return consume;
        }
    }
    static final class Board implements Runnable {
        static final WeakHashMap<View,Board> boards=new WeakHashMap<>();
        static Board of(View v){
            Board b=boards.get(v);
            if(b==null){b=new Board(v);boards.put(v,b);}
            return b;
        }
        final WeakReference<View> root;
        final ArrayList<WeakReference<NesGlass>> controls=new ArrayList<>();
        final NesOptions options;
        NesGlass drawing;
        boolean failed,scheduled,forwarding,captured,settings,blocked;
        WeakReference<NesGlass> contact=new WeakReference<>(null);
        float startX,startY;
        float originX,originY,rowWidth,rowHeight,mid;
        boolean reversed;
        float[] slots;
        boolean moved(NesGlass g){
            return !Float.isFinite(g.x+g.y)||Math.abs(g.x-originX)>g.dp||Math.abs(g.y-originY)>g.dp||
                rowWidth!=g.w||rowHeight!=g.h||mid!=g.cy||reversed!=g.rtl||
                !java.util.Arrays.equals(slots,g.centers);
        }
        long last;
        RuntimeShader shared;
        Board(View v){root=new WeakReference<>(v);options=new NesOptions(v.getContext());}
        RuntimeShader shader(){
            if(shared==null){
                try{shared=new RuntimeShader(NesShader.CODE);}
                catch(IllegalArgumentException ex){failed=true;throw ex;}
            }
            return shared;
        }
        // Keep consuming a drag after cancelling Compose until its final UP/CANCEL.
        void abandon(){
            NesGlass g=contact.get();
            if(g!=null){
                g.move.pressed=g.move.dragging=false;
                if(g.group==NAV)g.settle(true);
                g.dirty=true;
                g.move.rise=g.move.lift=g.move.velocity=0;
                g.refresh();
            }
            contact.clear();slots=null;settings=false;blocked=true;
        }
        void reset(){
            abandon();captured=blocked=false;last=0;
        }
        void register(NesGlass g){
            boolean known=false;
            for(int i=controls.size()-1;i>=0;i--){
                NesGlass a=controls.get(i).get();
                if(a==g){known=true;continue;}
                if(a==null||!a.attached()||a.owner!=root.get()){controls.remove(i);continue;}
                // A second row can belong to an outgoing screen. Never move
                // an in-flight gesture or a pending navigation between nodes.
                if(a.node==g.node){
                    if(a.group==g.group && a.kind==g.kind && (g.group!=NAV ||
                        a.w==g.w && a.h==g.h && a.rtl==g.rtl && a.cy==g.cy &&
                        java.util.Arrays.equals(a.destinations,g.destinations) &&
                        java.util.Arrays.equals(a.centers,g.centers))){
                        g.move.x=a.move.x;g.move.goal=a.move.goal;g.move.velocity=a.move.velocity;
                        g.move.lift=a.move.lift;g.move.rise=a.move.rise;g.fx=a.fx;g.fy=a.fy;
                        g.move.pressed=a.move.pressed;g.dirty=a.dirty;
                        if(g.group==NAV && a.active.equals(g.active)){
                            g.pending=a.pending;g.grace=a.grace;
                        }
                        if(contact.get()==a){
                            if(g.group==NAV&&!a.active.equals(g.active)){
                                abandon();g.move.pressed=false;g.move.velocity=0;
                            }else{
                                g.move.dragging=a.move.dragging;
                                contact=new WeakReference<>(g);
                            }
                        }
                        known=true;
                    }else if(contact.get()==a){
                        abandon();
                    }
                    controls.remove(i);
                }
            }
            boolean listed=false;
            for(WeakReference<NesGlass> ref:controls)if(ref.get()==g){listed=true;break;}
            if(!listed)controls.add(new WeakReference<>(g));
            if(!known){g.fx=g.w/2;g.fy=g.h/2;}
            if(g.group==NAV){

                if(contact.get()==g && moved(g))abandon();
                if(!g.move.dragging){
                    float target=g.pending<0?g.target():g.center(g.pending);
                    if((target-g.move.x)*g.move.velocity<0)g.move.velocity=0;
                    g.move.select(target,!known);
                    if(g.move.x!=g.move.goal||g.pending>=0||g.dirty)wake();
                }
            }
        }
        void wake(){
            View v=root.get();
            if(v!=null && !scheduled && v.isAttachedToWindow()){
                scheduled=true;v.postOnAnimation(this);
            }
        }
        @Override public void run(){
            scheduled=false;
            View v=root.get();
            if(v==null||!v.isShown()||!v.isAttachedToWindow()||v.getWindowVisibility()!=View.VISIBLE){
                reset();return;
            }
            NesGlass held=contact.get();
            if(held!=null&&(!held.attached()||!v.hasWindowFocus()))abandon();
            long now=System.nanoTime();
            float dt=last==0?1f/90:(now-last)*1e-9f;
            last=now;
            boolean again=false;
            for(int i=controls.size()-1;i>=0;i--){
                NesGlass a=controls.get(i).get();
                if(a==null||!a.attached()||a.owner!=root.get()){controls.remove(i);continue;}
                if(!a.usable)continue;
                NesMotion m=a.move;
                if(a.pending>=0){
                    // Hold the requested slot briefly while Compose commits.
                    // A redirect overrides this on rebind. A refusal times out.
                    a.grace-=Math.max(.001f,dt);
                    if(a.grace<=0)a.settle(false);
                    else again=true;
                }
                if(!a.dirty&&a!=contact.get()&&!m.pressed&&m.x==m.goal&&m.rise==0&&m.lift==0&&m.velocity==0)continue;
                a.dirty=false;
                if(ValueAnimator.areAnimatorsEnabled()){
                    again|=m.advance(dt,options.p(7),options.p(8));
                }else{m.x=m.goal;m.lift=m.pressed?1:0;m.velocity=m.rise=0;}
                // Root invalidation alone can leave a cached Compose layer at
                // a fractional center. Invalidate the draw node on the last frame too.
                if(a.group==NAV||a.original==null)a.refresh();
                else try{a.effect();}catch(RuntimeException | LinkageError ex){a.usable=false;a.refresh();}
            }
            v.invalidate();
            if(again)wake();else last=0;
        }
        void cancelNative(View v,MotionEvent original){
            MotionEvent cancel=MotionEvent.obtain(original);
            cancel.setAction(MotionEvent.ACTION_CANCEL);
            forwarding=true;
            try{v.dispatchTouchEvent(cancel);}finally{forwarding=false;cancel.recycle();}
        }
        boolean touch(View v,MotionEvent e){
            if(forwarding)return false;
            int action=e.getActionMasked();
            float x=e.getX(), y=e.getY();
            NesGlass g=contact.get();
            if(!Float.isFinite(x+y)){boolean eat=captured;reset();return eat;}
            if(action==MotionEvent.ACTION_DOWN){
                if(g!=null){
                    g.move.pressed=g.move.dragging=false;
                    if(g.group==NAV)g.settle(false);
                    wake();
                }
                captured=settings=blocked=false;slots=null;
                contact.clear();
                g=null;
                for(WeakReference<NesGlass> ref:controls){
                    NesGlass hit=ref.get();
                    if(hit==null||hit.owner!=v||!hit.hit(x,y)||(!hit.usable&&hit.group!=NAV))continue;
                    if(g!=null&&hit.group==NAV&&g.group==NAV)return false;
                    if(g==null||hit.w*hit.h<g.w*g.h)g=hit;
                }
                contact=new WeakReference<>(g);
                if(g==null)return false;
                g.move.pressed=true;
                g.fx=x-g.x;g.fy=y-g.y;startX=x;startY=y;
                g.dirty=true;
                if(g.group==NAV){
                    originX=g.x;originY=g.y;rowWidth=g.w;rowHeight=g.h;mid=g.cy;
                    reversed=g.rtl;slots=g.centers.clone();
                    if(g.pending>=0)g.settle(false);
                    blocked=!g.usable||Math.abs(g.fx-g.move.x)>g.pitch*.39f;
                    // Native selection decides the target after a tap.
                }
                wake();return false;
            }
            if(g==null||g.owner!=v||!g.attached()||g.group==NAV&&!g.measured||g.group!=NAV&&!g.usable){
                if(g!=null)abandon();
                boolean eat=captured;
                if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL)captured=false;
                return eat;
            }
            if(g.group==NAV && (action==MotionEvent.ACTION_MOVE||action==MotionEvent.ACTION_UP)){
                boolean invalid;
                try{g.locate();invalid=moved(g);}catch(RuntimeException | LinkageError stale){invalid=true;}
                if(invalid){
                    boolean eat=captured;
                    abandon();g.refresh();
                    if(action==MotionEvent.ACTION_UP)captured=false;
                    return eat;
                }
            }
            if(action==MotionEvent.ACTION_POINTER_DOWN){
                if(captured&&!settings){abandon();return true;}
                blocked=true;
                if(g.group==NAV&&e.getPointerCount()==2&&g.hit(e.getX(1),e.getY(1))&&!captured){
                    cancelNative(v,e);settings=captured=true;
                }
                if(e.getPointerCount()>2)settings=false;
                return captured;
            }
            if(action==MotionEvent.ACTION_MOVE){
                float dx=x-startX,dy=y-startY;
                int slop=ViewConfiguration.get(v.getContext()).getScaledTouchSlop();
                if(!captured&&Math.abs(dy)>slop&&Math.abs(dx)<=1.35f*Math.abs(dy))blocked=true;
                if(g.group==NAV&&captured&&!settings&&Math.abs(y-g.y-g.cy)>g.h){
                    abandon();return true;
                }
                if(!blocked&&g.group==NAV&&Math.abs(dx)>slop&&Math.abs(dx)>1.35f*Math.abs(dy)&&!captured){
                    cancelNative(v,e);captured=true;
                }
                g.fx=NesMotion.clamp(x-g.x,0,g.w);g.fy=NesMotion.clamp(y-g.y,0,g.h);
                if(captured&&!blocked&&g.group==NAV&&g.usable)g.move.dragBetween(g.fx,g.centers[0],g.centers[g.seen-1]);
                if(!captured&&blocked)g.move.pressed=false;
                wake();return captured;
            }
            if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
                boolean consume=captured,open=settings&&action==MotionEvent.ACTION_UP;
                boolean choose=captured&&g.group==NAV&&g.move.dragging&&!blocked&&action==MotionEvent.ACTION_UP
                    &&e.getPointerCount()==1&&Math.abs(y-g.y-g.cy)<=g.h&&v.hasWindowFocus();
                captured=settings=false;contact.clear();slots=null;
                g.move.dragging=g.move.pressed=false;
                g.dirty=true;
                int to=choose?g.nearest(x-g.x):-1;
                if(g.group==NAV){
                    g.settle(false);
                    if(choose&&to!=g.selected()){
                        g.pending=to;g.grace=.14f;
                        g.move.select(g.center(to),false);
                    }
                }
                wake();
                if(open)v.post(()->{
                    if(!v.isAttachedToWindow()||!v.isShown()||v.getWindowVisibility()!=View.VISIBLE)return;
                    try{options.show(v.getContext(),()->{
                        for(WeakReference<NesGlass> ref:controls){
                            NesGlass a=ref.get();
                            if(a!=null&&a.owner==v)a.refresh();
                        }
                    });}catch(RuntimeException | LinkageError dismissed){ /* host closed */ }
                });
                if(choose&&g.usable&&g.attached()&&v.isShown()&&to!=g.selected()){
                    try{g.navigate.invoke(g.destinations[to]);}
                    catch(RuntimeException | LinkageError stale){
                        g.settle(true);
                    }
                }
                return consume;
            }
            return captured;
        }
    }
}
