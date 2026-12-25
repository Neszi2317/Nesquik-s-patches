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
    static final int SOURCE=-1, TOP=0, NAV=1, INPUT=2, SIDE=3, DOT=4, MENU=5;
    static final int SMALL=0, CAPSULE=1, INNER=2, PANEL=3, BAR=4, CONTEXT=5;
    final int group, kind;
    int effectiveGroup;
    final NesMotion move=new NesMotion();
    Board board;
    View owner;
    gu50 node;
    float x,y,w,h,dp,fx,fy;
    int pad;
    RenderNode original, tile;
    boolean usable, rtl;
    Object active;
    Object[] destinations;
    Function1<Object,Object> navigate;
    NesGlass(int g,int k){group=effectiveGroup=g;kind=k;move.select(0,true);}

    // Limit changes to existing named Compose controls. No semantics or text inspection.
    static NesGlass match(String name){
        switch(name){
            case "ConversationMessageList": case "DotAssistantTranscript": case "SidebarList":
                return new NesGlass(SOURCE,BAR);
            case "ConversationTopBarIconButton": case "ConversationTopBarVoiceButton":
            case "ConversationTopBarNewChatButton": case "ConversationTitleMenuButton":
            case "TopAppBarControl": case "TopBarButton": case "TopBarPill": case "TopBarUpgradeButton":
            case "MainTabSidebarMenuButton": case "TemporaryChatActionsMenuButton":
            case "BackButton": case "OverflowMenuButton": case "ScrollToBottomButton":
            case "SearchNavigationIcon": case "NewChatButton": case "LockedModelPickerTrigger":
                return new NesGlass(TOP,SMALL);
            case "ConversationTopBarAction": case "ConversationTopBarPrimaryTitle": return new NesGlass(TOP,SMALL);
            case "ConversationComposerPill": case "ModularComposer": case "Composer":
                return new NesGlass(INPUT,CAPSULE);
            case "ComposerButton": case "ComposerIconButton": case "ComposerSubmitButton":
            case "ComposerAttachmentsButtonImpl": case "ModularComposerAttachmentsButton":
            case "DictationButton": case "DictationSimpleStopButton": case "DictationIconButtonImpl":
            case "SendButtonSurface": case "VoiceActionMicButton": case "SendButton":
                return new NesGlass(INPUT,INNER);
            case "SidebarMenuIcon": case "SidebarFloatingNewChatButton": case "SidebarAccountButton":
            case "SidebarLogoButton": case "SidebarTopRightButtons": case "ConversationSearchPill":
                return new NesGlass(SIDE,SMALL);
            case "DotsHeaderLayout": case "SimpleDotConversationControls": return new NesGlass(DOT,CONTEXT);
            case "SidebarTopBar": return new NesGlass(SIDE,CONTEXT);
            case "DotsHeaderName": case "NamePillLayout": case "DotsHeaderComputerIcon":
            case "SimpleDotControl": case "SimpleDotPauseControl": case "DotAssistantCallAnswerImpl":
                return new NesGlass(DOT,SMALL);
            case "SimpleDotComposer": return new NesGlass(DOT,CAPSULE);
            case "SimpleDotAttachmentButton": return new NesGlass(DOT,INNER);
            case "PopupMenuCard": case "BasicPopupMenu": case "ComposerToolsMenu":
            case "ComposerCameraMenuImpl": case "ModelPickerSliderPopup": case "MergedModelPickerSheetContent":
            case "ConversationMenu": case "MessageListItemInlineMenu": case "DotsReactionPicker":
                return new NesGlass(MENU,PANEL);
            default:return null;
        }
    }

    public static a3q0 decorate(a3q0 current,String tag){
        if(Build.VERSION.SDK_INT<33 || tag==null) return current;
        NesGlass g=match(tag);
        return g==null?current:dmo1.o(current,g);
    }

    public static NesGlass tabs(Object selected,ArrayList<?> items,Object unused,Function1<Object,Object> action){
        if(Build.VERSION.SDK_INT<33||action==null||items==null||items.size()<2||items.size()>12)return null;
        NesGlass g=new NesGlass(NAV,BAR);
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
    float center(int index){return NesMotion.center(index,destinations.length,w,rtl);}
    int nearest(float px){return NesMotion.nearest(px,destinations.length,w,rtl);}
    boolean attached(){return node instanceof z2q0 && ((z2q0)node).n && ((z2q0)node).h!=null;}
    void locate(){
        long pos=((z2q0)node).h.U(0L);
        x=Float.intBitsToFloat((int)(pos>>32)); y=Float.intBitsToFloat((int)pos);
    }
    boolean hit(float a,float b){
        if(!attached())return false;
        locate();
        return a>=x && b>=y && a<x+w && b<y+h;
    }
    @Override public Object invoke(Object o){
        qji0 scope=(qji0)o;
        n3h wrapper=scope.U0().a();
        if(!(wrapper instanceof e33) || !((e33)wrapper).a.isHardwareAccelerated()){
            scope.a();return eah1.a;
        }
        e33 holder=(e33)wrapper;
        Canvas out=holder.a;
        RecordingCanvas recording=null;
        try{
            node=scope.b;
            if(attached()){
                owner=umh0.X(node);
                board=Board.of(owner);
                dp=owner.getResources().getDisplayMetrics().density;
                long size=scope.n();
                w=Float.intBitsToFloat((int)(size>>32)); h=Float.intBitsToFloat((int)size);
                locate();
                effectiveGroup=board.context>=0 && group==TOP ? board.context : group;
                if(kind!=CONTEXT && eligible()){
                    pad=group==SOURCE?0:(int)Math.ceil(9*dp);
                    int width=(int)Math.ceil(w)+2*pad, height=(int)Math.ceil(h)+2*pad;
                    if(original==null)original=new RenderNode("Nesquik content");
                    original.setPosition(0,0,width,height);
                    original.setClipToBounds(false);
                    recording=original.beginRecording();
                }
            }
        }catch(RuntimeException | LinkageError unavailable){recording=null;}
        if(recording==null){
            if(kind==CONTEXT && board!=null){
                int previous=board.context;
                board.context=group;
                try{scope.a();}finally{board.context=previous;}
            }else scope.a();
            return eah1.a;
        }
        int old=board.mask;
        board.mask|=bit();
        holder.a=recording;
        try{
            recording.translate(pad,pad);
            scope.a(); // Exactly once, including rendering fallback. Never catch app draw failures.
        }finally{
            holder.a=out;board.mask=old;
            original.endRecording();
        }
        int save=out.save();
        try{
            out.translate(-pad,-pad);
            if(group==SOURCE){board.source(this);out.drawRenderNode(original);}
            else {
                usable=false;
                try{
                    board.register(this);
                    if(board.options.enabled[effectiveGroup]){
                        prepare();
                        effect();
                        usable=true;
                    }
                }catch(RuntimeException | LinkageError unavailable){usable=false;}
                if(usable){
                    out.clipRect(0,0,original.getWidth(),original.getHeight());
                    out.drawRenderNode(tile);
                }else out.drawRenderNode(original);
            }
        }finally{out.restoreToCount(save);}
        return eah1.a;
    }
    int bit(){return group==SOURCE?1:1<<(kind+1);}
    boolean eligible(){
        if(board.failed || !Float.isFinite(x+y+w+h)||w<12*dp||h<12*dp||w>4096||h>4096)return false;
        if(group==SOURCE)return board.anyEnabled() && board.mask==0 && w>140*dp && h>80*dp;
        if((board.mask&(1|bit()))!=0)return false;
        if(group==NAV)return w>h*1.35f&&h>=32*dp&&h<=110*dp&&w<=1000*dp;
        if(kind==CAPSULE)return h>=32*dp && h<=240*dp && w>=138*dp && w>h;
        if(kind==PANEL)return h<=440*dp && w<=620*dp;
        return w<=260*dp && h<=82*dp && w>=18*dp && h>=18*dp;
    }
    void prepare(){
        int width=original.getWidth(),height=original.getHeight();
        if(tile==null)tile=new RenderNode("Nesquik optical surface");
        tile.setPosition(0,0,width,height*2);
        RecordingCanvas c=tile.beginRecording();
        try{
            NesGlass scene=board.scene(this);
            if(scene!=null){
                c.save();
                c.clipRect(0,0,width,height);
                c.translate(scene.x-x+pad,scene.y-y+pad);
                c.drawRenderNode(scene.original);
                c.restore();
            }
            c.save();
            c.clipRect(0,height,width,height*2);
            c.translate(0,height);
            c.drawRenderNode(original);
            c.restore();
        }finally{tile.endRecording();}
    }
    void effect(){
        NesOptions o=board.options;
        RuntimeShader s=board.shader();
        boolean night=(owner.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
        boolean nav=group==NAV;
        float lift=NesMotion.clamp(move.lift,0,1.12f);
        float px=dp;
        s.setFloatUniform("extent",(float)original.getWidth(),(float)original.getHeight());
        s.setFloatUniform("inset",pad+(nav?3*px:0),pad+(nav?4*px:0));
        s.setFloatUniform("focus",pad+(nav?move.x:fx),pad+fy);
        s.setFloatUniform("optic",o.p(0),o.p(1),o.p(2),o.p(3));
        s.setFloatUniform("surface",o.p(4)*4*px,o.p(5),o.p(6),night?1f:0f);
        s.setFloatUniform("motion",lift,NesMotion.clamp(move.velocity/(px*900),-1,1),
            pad+move.x,nav?Math.min(w/destinations.length*.92f,88*px):1f);
        s.setFloatUniform("shape",kind==PANEL?22*px:kind==CAPSULE?Math.min(h/2,30*px):h/2,px,
            nav?1f:0f,kind==PANEL?1f:0f);
        tile.setRenderEffect(RenderEffect.createRuntimeShaderEffect(s,"layer"));
    }
    public static boolean touch(View host,MotionEvent event){
        if(Build.VERSION.SDK_INT<33)return false;
        Board b=Board.boards.get(host);
        return b!=null && b.touch(host,event);
    }
    static final class Board implements Runnable {
        static final WeakHashMap<View,Board> boards=new WeakHashMap<>();
        static Board of(View v){
            Board b=boards.get(v);
            if(b==null){b=new Board(v);boards.put(v,b);}
            return b;
        }
        final WeakReference<View> root;
        final ArrayList<WeakReference<NesGlass>> controls=new ArrayList<>(),sources=new ArrayList<>();
        final NesOptions options;
        int mask,context=-1;
        boolean failed,scheduled,forwarding,captured,settings,blocked;
        WeakReference<NesGlass> contact=new WeakReference<>(null);
        float startX,startY,offset;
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
        boolean anyEnabled(){
            for(boolean on:options.enabled)if(on)return true;
            return false;
        }
        void source(NesGlass s){
            for(int i=sources.size()-1;i>=0;i--){
                NesGlass a=sources.get(i).get();
                if(a==s)return;
                if(a==null||!a.attached()||a.node==s.node)sources.remove(i);
            }
            sources.add(new WeakReference<>(s));
            for(WeakReference<NesGlass> ref:controls){
                NesGlass a=ref.get();
                if(a!=null&&a.attached())ykh.E(a.node);
            }
        }
        NesGlass scene(NesGlass target){
            NesGlass best=null;float area=0;
            for(int i=sources.size()-1;i>=0;i--){
                NesGlass s=sources.get(i).get();
                if(s==null||!s.attached()||!s.original.hasDisplayList()){sources.remove(i);continue;}
                s.locate();
                float overlap=Math.max(0,Math.min(s.x+s.w,target.x+target.w)-Math.max(s.x,target.x))
                    *Math.max(0,Math.min(s.y+s.h,target.y+target.h)-Math.max(s.y,target.y));
                if(overlap>area){area=overlap;best=s;}
            }
            return best;
        }
        void register(NesGlass g){
            boolean known=false;
            for(int i=controls.size()-1;i>=0;i--){
                NesGlass a=controls.get(i).get();
                if(a==g){known=true;continue;}
                if(a==null||!a.attached()){controls.remove(i);continue;}
                if(a.node==g.node||g.group==NAV&&a.group==NAV){
                    if(a.group==g.group&&a.kind==g.kind){
                        g.move.x=a.move.x;g.move.goal=a.move.goal;g.move.velocity=a.move.velocity;
                        g.move.lift=a.move.lift;g.move.rise=a.move.rise;g.fx=a.fx;g.fy=a.fy;
                        g.move.pressed=a.move.pressed;
                        if(contact.get()==a){
                            if(a.group==NAV&&(!java.util.Arrays.equals(a.destinations,g.destinations)||a.w!=g.w)){
                                blocked=true;g.move.pressed=false;
                            }else g.move.dragging=a.move.dragging;
                            contact=new WeakReference<>(g);
                        }
                        known=true;
                    }
                    controls.remove(i);
                }
            }
            boolean listed=false;
            for(WeakReference<NesGlass> ref:controls)if(ref.get()==g){listed=true;break;}
            if(!listed)controls.add(new WeakReference<>(g));
            if(!known){g.fx=g.w/2;g.fy=g.h/2;}
            if(g.group==NAV){
                g.rtl=g.owner.getLayoutDirection()==View.LAYOUT_DIRECTION_RTL;
                if(!g.move.dragging && !listed){
                    g.move.select(g.center(g.selected()),!known);
                    if(g.move.x!=g.move.goal)wake();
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
                last=0;return;
            }
            long now=System.nanoTime();
            float dt=last==0?1f/90:(now-last)*1e-9f;
            last=now;
            boolean again=false;
            for(int i=controls.size()-1;i>=0;i--){
                NesGlass a=controls.get(i).get();
                if(a==null||!a.attached()){controls.remove(i);continue;}
                if(!a.usable)continue;
                NesMotion m=a.move;
                if(a!=contact.get()&&m.x==m.goal&&m.rise==0&&m.lift==0&&m.velocity==0)continue;
                if(ValueAnimator.areAnimatorsEnabled()){
                    again|=m.advance(dt,options.p(7),options.p(8));
                }else{m.x=m.goal;m.lift=m.pressed?1:0;m.velocity=m.rise=0;}
                try{a.effect();}catch(RuntimeException | LinkageError ex){a.usable=false;ykh.E(a.node);}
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
            if(action==MotionEvent.ACTION_DOWN){
                if(g!=null){g.move.pressed=g.move.dragging=false;wake();}
                captured=settings=blocked=false;
                g=null;
                for(WeakReference<NesGlass> ref:controls){
                    NesGlass hit=ref.get();
                    if(hit==null||!hit.hit(x,y)||(!hit.usable&&hit.group!=NAV))continue;
                    if(g==null||hit.w*hit.h<g.w*g.h)g=hit;
                }
                contact=new WeakReference<>(g);
                if(g==null)return false;
                g.move.pressed=true;
                g.fx=x-g.x;g.fy=y-g.y;startX=x;startY=y;
                offset=g.fx-g.move.x;
                if(g.group==NAV){
                    blocked=!g.usable||Math.abs(offset)>Math.min(g.w/g.destinations.length*.5f,48*g.dp);
                    if(g.usable)g.move.select(g.center(g.nearest(g.fx)),false);
                }
                wake();return false;
            }
            if(g==null||!g.attached()){
                contact.clear();
                boolean eat=captured;
                if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL)captured=false;
                return eat;
            }
            if(action==MotionEvent.ACTION_POINTER_DOWN){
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
                if(!captured&&Math.abs(dy)>slop&&Math.abs(dy)>Math.abs(dx))blocked=true;
                if(!blocked&&g.group==NAV&&Math.abs(dx)>slop&&!captured){
                    cancelNative(v,e);captured=true;
                }
                g.fx=NesMotion.clamp(x-g.x,0,g.w);g.fy=NesMotion.clamp(y-g.y,0,g.h);
                if(captured&&!blocked&&g.group==NAV)g.move.drag(g.fx-offset,g.w,g.destinations.length);
                if(!captured&&blocked)g.move.pressed=false;
                wake();return captured;
            }
            if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
                boolean consume=captured,open=settings&&action==MotionEvent.ACTION_UP;
                boolean nativeTap=!captured&&action==MotionEvent.ACTION_UP&&g.hit(x,y)
                    &&Math.abs(x-startX)<ViewConfiguration.get(v.getContext()).getScaledTouchSlop();
                boolean choose=g.group==NAV&&g.move.dragging&&!blocked&&action==MotionEvent.ACTION_UP;
                captured=settings=false;contact.clear();
                g.move.dragging=g.move.pressed=false;
                int to=-1;
                if(g.group==NAV){
                    to=choose?g.nearest(x-g.x-offset):nativeTap?g.nearest(x-g.x):g.selected();
                    g.move.select(g.center(to),false);
                }
                wake();
                if(open)v.post(()->{
                    if(!v.isAttachedToWindow())return;
                    try{options.show(v.getContext(),()->{
                        for(WeakReference<NesGlass> ref:controls){
                            NesGlass a=ref.get();
                            if(a!=null&&a.attached())ykh.E(a.node);
                        }
                    });}catch(WindowManager.BadTokenException dismissed){ /* host closed */ }
                });
                if(choose&&to!=g.selected())g.navigate.invoke(g.destinations[to]);
                return consume;
            }
            return captured;
        }
    }
}
