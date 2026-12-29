"""Run production draw/gesture code with a fake host. No Android execution or real GPU."""
import json, os, sys, re, tempfile, subprocess
from pathlib import Path
src=Path(__file__).resolve().parents[1]
tools=Path(sys.argv[1]).resolve()
cp=os.pathsep.join(str(tools/name) for name in ['android.jar','kotlin-stdlib-2.4.jar'])
fakes={
'os.Build':'public class Build {public static class VERSION {public static int SDK_INT=37;}}',
'animation.ValueAnimator':'public class ValueAnimator {public static boolean areAnimatorsEnabled(){return true;}}',
'util.DisplayMetrics':'public class DisplayMetrics {public static float density=1;}',
'content.res.Configuration':'public class Configuration { public static final int UI_MODE_NIGHT_MASK=48,UI_MODE_NIGHT_YES=32; public int uiMode=32;}',
'content.res.Resources':'''public class Resources {
public android.util.DisplayMetrics getDisplayMetrics(){return new android.util.DisplayMetrics();}
public Configuration getConfiguration(){return new Configuration();}}''',
'view.ViewConfiguration':'''public class ViewConfiguration {
public static ViewConfiguration get(android.content.Context ctx){return new ViewConfiguration();}
public int getScaledTouchSlop(){return 8;}}''',
'view.MotionEvent':'''public class MotionEvent {
public static final int ACTION_DOWN=0,ACTION_UP=1,ACTION_MOVE=2,ACTION_CANCEL=3,ACTION_POINTER_DOWN=5;
public int action; public float x,y;
public MotionEvent(int a,float x,float y){action=a;this.x=x;this.y=y;}
public static MotionEvent obtain(MotionEvent e){return new MotionEvent(e.action,e.x,e.y);}
public int getActionMasked(){return action;} public void setAction(int a){action=a;}
public int getPointerCount(){return action==5?2:1;}
public float getX(){return x;}public float getY(){return y;}
public float getX(int i){return x+40;}public float getY(int i){return y;}
public void recycle(){}}''',
'view.View':'''public class View {
public static final int LAYOUT_DIRECTION_RTL=1,VISIBLE=0;
public boolean focus=true; public boolean hasWindowFocus(){return focus;} public boolean attached=true; public int canceled,rtl; public Runnable scheduled;
public android.content.Context getContext(){return null;}
public android.content.res.Resources getResources(){return new android.content.res.Resources();}
public int getWidth(){return 1440;}public int getHeight(){return 2600;}public int getLayoutDirection(){return rtl;}public boolean isAttachedToWindow(){return attached;}
public boolean isShown(){return true;} public int getWindowVisibility(){return VISIBLE;}
public void postOnAnimation(Runnable task){assert scheduled==null;scheduled=task;}
public boolean post(Runnable task){task.run();return true;}
public void invalidate(){} public boolean dispatchTouchEvent(MotionEvent e){assert e.action==3;canceled++;return true;}
}''',
'graphics.Canvas':'''public class Canvas {public int count;
public boolean isHardwareAccelerated(){return true;}
public void drawRenderNode(RenderNode r){assert !r.recording;count++;}
public void translate(float x,float y){} public int save(){return 1;}
public boolean clipRect(int l,int t,int r,int b){return true;}
public void restore(){} public void restoreToCount(int count){} }''',
'graphics.RecordingCanvas':'public class RecordingCanvas extends Canvas {}',
'graphics.RenderNode':'''public class RenderNode {
public boolean recording; public int w,h; public RenderNode(String s){}
public void setClipToBounds(boolean x){} public int getWidth(){return w;} public int getHeight(){return h;}
public void setPosition(int x,int y,int r,int b){w=r;h=b;}
public RecordingCanvas beginRecording(){assert !recording;recording=true;return new RecordingCanvas();}
public void endRecording(){assert recording;recording=false;} public boolean hasDisplayList(){return true;}
public int local,back;public static boolean fail;
public boolean setBackdropRenderEffect(RenderEffect e){if(fail)throw new UnsupportedOperationException();back++;return true;}
public void setRenderEffect(RenderEffect e){local++;} }''',
'graphics.RuntimeShader':'''public class RuntimeShader { public RuntimeShader(String s){}
public void setFloatUniform(String key,float... values){for(float v:values)assert Float.isFinite(v);} }''',
'graphics.RenderEffect':'''public class RenderEffect {
public static RenderEffect createRuntimeShaderEffect(RuntimeShader s,String name){return new RenderEffect();} }''',
}
host="""
import android.graphics.*;
import android.view.*;
import java.util.*;
import kotlin.jvm.functions.Function1;
interface a3q0 {}
interface c4z {}
interface gu50 extends c4z {}
interface n3h {}
interface mqz {}
class cwm0 {public mqz a=new mqz(){};}
class e33 implements n3h {public Canvas a=new Canvas();}
class j08 { e33 h=new e33(); public n3h a(){return h;} }
class gzr0 {boolean stale; float x,y;
    public long U(long p){
        if(stale)throw new IllegalStateException("layout detached");
        return ((long)Float.floatToIntBits(x)<<32)|(Float.floatToIntBits(y)&0xffffffffL);
    } }
class z2q0 implements gu50 { public gzr0 h=new gzr0(); public boolean n=true; }
class tii0 {
    int w,h;float x,y;boolean attached=true;
    tii0(int w,int h,float x,float y){this.w=w;this.h=h;this.x=x-w*.5f;this.y=y-h*.5f;}
    public boolean f(){return attached;}
    public long m(tii0 child,long zero){
        return ((long)Float.floatToIntBits(child.x)<<32)|(Float.floatToIntBits(child.y)&0xffffffffL);
    }
    public long e(){return ((long)w<<32)|h;}
}
class y28 { float position; public Object invoke(){return position;} }
class xqw0 {public y28 a=new y28();public tii0[] b;}
class vqw0 extends z2q0 { public xqw0 o=new xqw0(); public tii0 q=new tii0(0,0,0,0); }
class qji0 {
    int w,h,count; j08 ctx=new j08();public gu50 b=new z2q0();
    qji0(int w,int h){this.w=w;this.h=h;}
    Runnable children;
    qji0 at(float x,float y){var c=((z2q0)b).h;c.x=x;c.y=y;return this;}
    public void a(){count++;if(children!=null)children.run();}
    public long n(){return ((long)Float.floatToIntBits(w)<<32)|Float.floatToIntBits(h);}
    public j08 U0(){return ctx;}
}
class dmo1 { public static a3q0 o(a3q0 mod,Function1<?,?> block){return mod;} }
class umh0 { static View v=new View(); public static View X(c4z node){return v;} }
class ykh { static int frames; public static void E(gu50 drawNode){frames++;assert ((z2q0)drawNode).n;} }
class eah1 {public static eah1 a;}
class NesShader {static final String CODE="";}
class NesOptions {int[] value=new int[9];boolean[] enabled={true,true,true,true,true,true};int dialogs;
NesOptions(android.content.Context c){} float p(int k){return 1;}
void show(android.content.Context c,Runnable apply){dialogs++;apply.run();}}
class Host {
    static float nativePosition=-1;
    // Mirror the injected dispatch guard. The counters below stand in for
    // Compose actions, not a running Android popup, IME or picker.
    static void tap(float x,float y,Runnable nativeAction){
        assert !event(0,x,y);
        assert !event(1,x,y);
        nativeAction.run();
    }
    static void attachments(int group,float density,boolean keyboard){
        android.util.DisplayMetrics.density=density;
        var host=umh0.v=new View();
        int width=density>2?840:934;
        int h=density>2?136:82;
        int x=density>2?52:173;
        int y=(keyboard?1100:(density>2?1705:1845));
        var field=new NesGlass(group,NesGlass.FIELD);
        var scope=new qji0(width,h).at(x,y);
        draw(field,scope);assert field.usable;
        var tabs=new ArrayList<cwm0>();for(int i=0;i<3;i++)tabs.add(new cwm0());
        int[] hits=new int[6];
        var bar=NesGlass.tabs(tabs.get(group==NesGlass.DOT?1:0).a,tabs,null,t->{hits[5]++;return null;});
        var row=new qji0(656,157).at(144,1852);
        row.children=()->{assert marker(new tii0(162,100,102,73),new tii0(162,100,328,73),new tii0(162,100,554,73));};
        if(!keyboard&&density>2)draw(bar,row);
        for(int i=0;i<40;i++){
            umh0.v=host;
            tap(x+h/2,y+h/2,()->hits[0]++);
            assert hits[0]==i+1 && host.canceled==0 && hits[5]==0;
            settle(field);
            // A popup is a distinct Compose owner.
            umh0.v=new View();
            var menu=new NesGlass(NesGlass.MENU,NesGlass.POPUP);
            int height=(int)(256*density);
            var card=new qji0((int)(246*density),height).at(x,y+h-height);
            draw(menu,card);assert menu.usable;
            int choice=i%4;
            tap(x+80,y+h-height+(choice+.5f)*height/4,()->hits[choice+1]++);
            settle(menu);assert umh0.v.canceled==0;
        }
        assert Arrays.equals(hits,new int[]{40,10,10,10,10,0});
    }
    static boolean event(int a,float x,float y){return NesGlass.touch(umh0.v,new MotionEvent(a,x,y));}
    static void settle(NesGlass g){
        for(int i=0;umh0.v.scheduled!=null;i++){
            assert i<180;
            Runnable task=umh0.v.scheduled;umh0.v.scheduled=null;
            g.board.last=System.nanoTime()-16666667;
            task.run();
        }
    }
    static void draw(NesGlass g,qji0 s){
        int count=s.count;Canvas orig=s.ctx.h.a;g.invoke(s);
        assert s.count==count+1 && orig==s.ctx.h.a;
        assert g.board==null||g.board.drawing==null;
    }
    static boolean marker(tii0... coords){
        var m=new vqw0();m.o.b=coords;
        var active=NesGlass.Board.of(umh0.v).drawing;
        if(active!=null){
            m.h=((z2q0)active.node).h;
            m.o.a.position=nativePosition<0?active.selected():nativePosition;
        }
        qji0 s=new qji0(0,0);s.b=m;
        return NesGlass.marker(m,s);
    }
    static qji0 row(NesGlass g,int n){
        var s=new qji0(n*80,60);
        var coords=new tii0[n];
        for(int i=0;i<n;i++)coords[i]=new tii0(62,38,40+80*(umh0.v.rtl==1?n-1-i:i),30);
        s.children=()->{assert marker(coords);};
        draw(g,s);assert g.usable && s.ctx.h.a.count==1;
        return s;
    }
    public static void main(String[] args) {
        android.os.Build.VERSION.SDK_INT=Integer.getInteger("test.api");
        int effects=android.os.Build.VERSION.SDK_INT>=37?1:0;
        System.out.println("Simulated API "+android.os.Build.VERSION.SDK_INT);
        for(int rtl=0;rtl<=1;rtl++) for(int n=2;n<=12;n++){
            umh0.v=new View();umh0.v.rtl=rtl;
            ArrayList<cwm0> tabs=new ArrayList<>();for(int i=0;i<n;i++)tabs.add(new cwm0());
            ArrayList<Object> hits=new ArrayList<>();
            var g=NesGlass.tabs(tabs.get(0).a,tabs,null,hits::add);
            row(g,n);
            float a=g.center(0),b=g.center(n-1);
            assert !event(0,a,30);settle(g);assert g.move.lift==1;
            assert event(2,b,30);assert g.move.x==b && hits.isEmpty();
            assert event(2,a,30);assert hits.isEmpty();
            assert event(2,b,30);assert hits.isEmpty();
            assert event(1,b,30);settle(g);
            assert hits.equals(List.of(tabs.get(n-1).a)) && umh0.v.canceled==1 && g.move.lift==0;
            g.move.select(a,true);
            assert !event(0,a,30);assert event(2,b,30);assert event(3,b,30);settle(g);
            assert hits.size()==1 && g.move.x==a;
            assert !event(0,a,30);assert !event(2,a,2);assert !event(1,a,2);settle(g);
            assert !event(0,b,30);assert !event(1,b,30);settle(g);
            assert hits.size()==1 && g.move.x==a;
            var next=NesGlass.tabs(tabs.get(n-1).a,tabs,null,hits::add);
            ((z2q0)g.node).n=false;row(next,n);settle(next);assert next.move.x==b;
            g=next;
            assert !event(0,20,30);assert event(5,20,30);assert event(1,20,30);settle(g);
            assert g.board.options.dialogs==1 && hits.size()==1;
        }
        System.out.println("22 tab layouts: release only, reverse, cancel, vertical, tap delegation, settings, idle OK");
        for(int group:new int[]{NesGlass.DOT,NesGlass.INPUT})
            for(float density:new float[]{1.575f,2.625f})
                for(boolean keyboard:new boolean[]{false,true})attachments(group,density,keyboard);
        System.out.println("320 simulated first taps and 320 delegated row taps, 2 composer groups x 2 densities x 2 IME positions OK");
        assert NesGlass.match("PopupMenuCard")==null;
        for(float density:new float[]{1.575f,2.625f}){
            android.util.DisplayMetrics.density=density;
            umh0.v=new View();
            var menu=new NesGlass(NesGlass.MENU,NesGlass.POPUP);
            var card=new qji0((int)(246*density),(int)(256*density)).at(80,1250);
            draw(menu,card);assert menu.usable;
            for(int repeat=0;repeat<30;repeat++)for(int item=0;item<4;item++){
                float y=1250+(32+64*item)*density;
                assert !event(0,169,y)&&!event(2,170,y);settle(menu);
                assert menu.move.lift==1&&menu.fy==y-1250;
                assert !event(1,170,y);settle(menu);
                assert menu.move.lift==0&&umh0.v.canceled==0;
            }
            for(int x:new int[]{52,760}){
                var top=new NesGlass(NesGlass.TOP,NesGlass.ICON);
                draw(top,new qji0((int)(48*density),(int)(48*density)).at(x,116));
                assert top.usable&&!event(0,x+25,155);settle(top);
                assert top.move.lift==1&&!event(1,x+25,155);settle(top);
            }
        }
        android.util.DisplayMetrics.density=1;
        System.out.println("2 densities, top controls, 240 popup row sequences delegated, no generated click or cancel OK");
        for(String tag:args){
            umh0.v=new View();
            var g=NesGlass.match(tag);assert g!=null;
            var s=new qji0(g.kind==NesGlass.POPUP?180:48,48);
            draw(g,s);assert g.usable && g.original!=null && s.ctx.h.a.count==1;
            assert !event(0,20,20);settle(g);draw(g,s);
            assert g.original!=null && g.move.lift==1 && s.ctx.h.a.count==2;
            assert !event(1,20,20);settle(g);draw(g,s);
            assert g.original!=null && g.move.lift==0;
            ((z2q0)s.b).h.stale=true;
            assert !event(0,22,22) && g.board.contact.get()==null;
            ((z2q0)s.b).h.stale=false;
            assert !event(0,22,22);
            ((z2q0)s.b).n=false;
            settle(g);assert !event(1,22,22);
            for(int[] size:new int[][]{{22,22},{800,500},{20,65},{680,400}}){
                var other=NesGlass.match(tag);draw(other,new qji0(size[0],size[1]));
                assert !other.usable&&other.original==null;
            }
        }
        System.out.println(args.length+" control and menu tags: idle, press, release, sizing, stale layout and project transition OK");
        for(String name:new String[]{"DotsAvatarRenderer","DotsHeaderName","NamePillLayout","DotsHeaderLayout",
           "MessageListItemImpl","DotAssistantTranscript","SidebarList","AllChatsProjectRow","ProjectHome","ProjectListItem","ProjectListItemImpl","ProjectListLazyColumn","ProjectHomeTabs","ProjectListProjectRow",
           "ConversationMessageList","Composer","ModularComposer","SimpleDotComposer",
           "ConversationComposerPill","BackButton","SimpleDotControl","OverflowMenuButton","ConversationMenu"})
            assert NesGlass.match(name)==null:name;
        for(int group:new int[]{NesGlass.INPUT,NesGlass.DOT}){
            umh0.v=new View();
            var field=new NesGlass(group,NesGlass.FIELD);
            var icon=new NesGlass(group,NesGlass.ICON);
            var child=new qji0(48,48).at(20,760);
            var surface=new qji0(320,52).at(20,758);
            surface.children=()->icon.invoke(child);
            draw(field,surface);assert field.usable && !icon.usable && child.count==1;
            assert field.original.local==1 && field.original.back==effects && child.ctx.h.a.count==0;
            for(int i=0;i<100;i++)draw(field,surface);
            assert field.original.local==1 && field.original.back==effects;
            surface.at(20,360);draw(field,surface);assert field.hit(120,380) && !field.hit(120,780);
            assert !event(0,42,379);settle(field);assert field.move.lift==1;
            assert !event(2,106,389);settle(field);assert field.fx==86;
            assert !event(1,106,389);settle(field);
            for(int h:new int[]{84,154,201,220,52}){
                surface.h=h;draw(field,surface);
                assert field.usable==(h<202);
            }
            surface.at(20,2650);draw(field,surface);assert !field.usable;
            surface.at(20,760);surface.h=54;
            RenderNode.fail=true;draw(field,surface);
            assert field.usable && field.backdropFailed==(effects==1);
            RenderNode.fail=false;
            field.board.options.enabled[group]=false;
            draw(field,surface);assert !field.usable;
        }
        var name=new NesGlass(NesGlass.DOT,NesGlass.NAME);
        umh0.v=new View();
        var label=new qji0(58,38);draw(name,label);assert name.usable;
        label.w=172;draw(name,label);assert !name.usable;
        System.out.println("Composer and Dots: resizing, simulated IME movement, nested icons, offscreen, fallback, 100 filter reuses OK");
        umh0.v=new View();android.util.DisplayMetrics.density=2.625f;
        ArrayList<cwm0> tabs=new ArrayList<>();for(int i=0;i<3;i++)tabs.add(new cwm0());
        ArrayList<Object> hits=new ArrayList<>();
        var g=NesGlass.tabs(tabs.get(0).a,tabs,null,hits::add);
        var s=new qji0(656,157).at(144,1852);
        var items=new tii0[]{new tii0(162,100,102,73),new tii0(162,100,328,73),new tii0(162,100,554,73)};
        assert !marker(items);
        s.children=()->{assert marker(items);};
        draw(g,s);assert g.usable && g.x+g.move.x==246 && g.cy+g.y==1925;
        assert g.pitch==226 && g.x+g.center(2)==698;
        assert !g.hit(246,2030)&&!g.hit(105,1925)&&g.hit(246,1925);
        assert !event(0,246,1925)&&event(2,472,1925)&&g.move.x+g.x==472;
        assert event(1,698,1925)&&hits.equals(List.of(tabs.get(2).a));
        settle(g);assert g.move.x==102; // ignored navigation callback
        int refreshed=ykh.frames;
        for(int i=0;i<90;i++){
            int dest=(i+1)%3;
            nativePosition=i%2==0?0:1.5f;
            g=NesGlass.tabs(tabs.get(dest).a,tabs,null,hits::add);
            draw(g,s);settle(g);
            assert g.move.x==g.center(dest)&&g.move.goal==g.move.x;
        }
        assert ykh.frames>refreshed;
        nativePosition=Float.NaN;
        var recreated=NesGlass.tabs(tabs.get(1).a,tabs,null,hits::add);
        var other=new qji0(656,157).at(144,1852);
        other.children=s.children;
        draw(recreated,other);
        assert recreated.move.x==328 && g.move.x==102;
        assert !event(0,246,1925)&&!event(2,472,1925)&&!event(1,472,1925);
        ((z2q0)other.b).n=false;
        nativePosition=-1;
        for(int i=0;i<100;i++){
            assert !event(0,266,1925)&&event(2,472,1925);
            assert g.move.x==328;
            switch(i%5){
                case 0:assert event(3,472,1925);break;
                case 1:assert event(5,472,1925)&&event(1,698,1925);break;
                case 2:assert event(2,698,1660)&&event(1,698,1925);break;
                case 3:umh0.v.focus=false;settle(g);umh0.v.focus=true;assert event(1,698,1925);break;
                default:assert event(1,246,1925);
            }
            settle(g);assert g.move.x==102 && !g.move.dragging && hits.size()==1;
            assert !event(0,246,1925)&&!event(2,265,1905)&&!event(2,500,1905)&&!event(1,500,1905);
            settle(g);
        }
        assert !event(0,246,1925)&&event(2,467,1925)&&event(1,472,1925);
        assert g.move.goal==328&&hits.size()==2;
        g=NesGlass.tabs(tabs.get(1).a,tabs,null,hits::add);
        draw(g,s);settle(g);assert g.move.x==328&&g.pending<0;
        assert !event(0,472,1925)&&event(2,698,1925);
        g=NesGlass.tabs(tabs.get(0).a,tabs,null,hits::add);
        draw(g,s);assert event(1,698,1925);settle(g);
        assert hits.size()==2&&g.move.x==102;
        hits.remove(1);
        System.out.println("90 native changes, stale/NaN progress, recreation, concurrent rows, 100 interrupted gestures, diagonal scroll, accepted/refused navigation and back OK");
        assert !event(0,246,1925)&&event(2,472,1925);
        ((z2q0)s.b).h.stale=true;
        assert event(1,698,1925)&&hits.size()==1;settle(g);
        ((z2q0)s.b).h.stale=false;
        assert !event(0,246,1925)&&event(2,472,1925);
        ((z2q0)s.b).n=false;settle(g);
        assert event(1,698,1925)&&hits.size()==1;
        assert !g.move.dragging&&!g.move.pressed;
        ((z2q0)s.b).n=true;
        draw(g,s);
        assert !event(0,246,1925)&&event(2,472,1925);
        // Accumulated movement must be checked against DOWN, even with a draw per frame.
        for(int i=1;i<=5;i++){draw(g,s.at(144,1852-i));assert event(2,472,1925);}
        assert event(1,698,1925)&&hits.size()==1&&!g.move.dragging&&g.move.x==102;
        draw(g,s.at(144,1852));
        assert !event(0,246,1925)&&event(2,472,1925);
        s.w=660;draw(g,s);
        assert event(1,698,1925)&&hits.size()==1&&!g.move.pressed&&g.move.x==102;
        s.w=656;draw(g,s);
        assert !event(0,246,1925)&&event(2,472,1925);
        s.children=()->{assert !marker(items[0]);};
        draw(g,s);assert event(1,698,1925)&&!g.move.dragging&&hits.size()==1;
        s.children=()->{assert marker(items);};
        draw(g,s);settle(g);assert g.move.x==102;
        System.out.println("Reattach, cumulative row drift, resize and partial layout during drag OK");
        s.children=()->{assert !marker(items[0]);};
        draw(g,s);assert !g.usable && !g.hit(246,1925);
        items[2].attached=false;s.children=()->{assert !marker(items);};
        draw(g,s);assert !g.usable && !g.hit(246,1925);
        items[2].attached=true;
        g.board.options.enabled[NesGlass.NAV]=false;
        draw(g,s);assert !g.usable && g.hit(246,1925);
        assert !event(0,246,1925) && !event(2,472,1925) && !event(1,698,1925);
        g.board.options.enabled[NesGlass.NAV]=true;
        s.children=()->{assert !marker(items[0]);};
        draw(g,s);assert !g.usable && !g.hit(246,1925);
        s.children=()->{throw new IllegalArgumentException("native draw");};
        Canvas orig=s.ctx.h.a;
        try{g.invoke(s);throw new AssertionError();}
        catch(IllegalArgumentException ex){assert ex.getMessage().equals("native draw");}
        assert g.board.drawing==null && s.ctx.h.a==orig && !g.original.recording;
        System.out.println("S24 945x2048: 246/472/698 @ 1925, system strip, missing slots, transition and canvas restoration OK");
    }
}
"""
with tempfile.TemporaryDirectory() as tmp:
    files=[]
    for name,value in fakes.items():
        p=Path(tmp)/(name.split('.')[-1]+'.java')
        p.write_text('package android.'+name.rsplit('.',1)[0]+';'+value)
        files.append(str(p))
    p=Path(tmp)/'Host.java';p.write_text(host)
    runtime=src/'runtime/NesGlass.java'
    subprocess.run(['javac','-proc:none','-d',tmp,'-cp',cp,*files,str(p),str(runtime),str(src/'runtime/NesMotion.java')],check=True)
    for api in (33,37):
        subprocess.run(['java',f'-Dtest.api={api}','-Xverify:all','-ea','-cp',tmp+os.pathsep+cp,'Host',*re.findall(r'case "([^"]+)"',runtime.read_text())],check=True)
