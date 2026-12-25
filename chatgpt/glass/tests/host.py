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
public boolean attached=true; public int canceled,rtl; public Runnable scheduled;
public android.content.Context getContext(){return null;}
public android.content.res.Resources getResources(){return new android.content.res.Resources();}
public int getLayoutDirection(){return rtl;}public boolean isAttachedToWindow(){return attached;}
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
public void setRenderEffect(RenderEffect e){} }''',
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
class xqw0 {public tii0[] b;}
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
class ykh { public static void E(gu50 drawNode){assert ((z2q0)drawNode).n;} }
class eah1 {public static eah1 a;}
class NesShader {static final String CODE="";}
class NesOptions {boolean[] enabled={true,true,true,true,true,true};int dialogs;
NesOptions(android.content.Context c){} float p(int k){return 1;}
void show(android.content.Context c,Runnable apply){dialogs++;apply.run();}}
class Host {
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
        if(active!=null)m.h=((z2q0)active.node).h;
        qji0 s=new qji0(0,0);s.b=m;
        return NesGlass.marker(m,s);
    }
    static qji0 row(NesGlass g,int n){
        var s=new qji0(n*80,60);
        var coords=new tii0[n];
        for(int i=0;i<n;i++)coords[i]=new tii0(62,38,40+80*i,30);
        s.children=()->{assert marker(coords);};
        draw(g,s);assert g.usable && s.ctx.h.a.count==1;
        return s;
    }
    public static void main(String[] args) {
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
            row(next,n);settle(next);assert next.move.x==b;
            g=next;
            assert !event(0,20,30);assert event(5,20,30);assert event(1,20,30);settle(g);
            assert g.board.options.dialogs==1 && hits.size()==1;
        }
        System.out.println("22 tab layouts: release only, reverse, cancel, vertical, tap delegation, settings, idle OK");
        for(String tag:args){
            umh0.v=new View();
            var g=NesGlass.match(tag);assert g!=null;
            var s=new qji0(48,48);
            draw(g,s);assert g.usable && g.original==null && s.ctx.h.a.count==0;
            assert !event(0,20,20);settle(g);draw(g,s);
            assert g.original!=null && g.move.lift==1 && s.ctx.h.a.count==1;
            assert !event(1,20,20);settle(g);draw(g,s);
            assert g.original==null && g.move.lift==0;
            ((z2q0)s.b).h.stale=true;
            assert !event(0,22,22) && g.board.contact.get()==null;
            ((z2q0)s.b).h.stale=false;
            assert !event(0,22,22);
            ((z2q0)s.b).n=false;
            settle(g);assert !event(1,22,22);
            for(int[] size:new int[][]{{22,22},{256,196},{171,48},{360,120}}){
                var other=NesGlass.match(tag);draw(other,new qji0(size[0],size[1]));
                assert !other.usable&&other.original==null;
            }
        }
        System.out.println(args.length+" button tags: idle, press, release, sizing, stale layout and project transition OK");
        for(String name:new String[]{"DotsAvatarRenderer","DotsHeaderName","NamePillLayout","DotsHeaderLayout",
           "MessageListItemImpl","DotAssistantTranscript","SidebarList","AllChatsProjectRow","ProjectHome","ProjectListItem","ProjectListItemImpl","ProjectListLazyColumn","ProjectHomeTabs","ProjectListProjectRow",
           "ConversationMessageList","PopupMenuCard","Composer","ModularComposer","SimpleDotComposer",
           "ConversationComposerPill","BackButton","SimpleDotControl","OverflowMenuButton","ConversationMenu"})
            assert NesGlass.match(name)==null:name;
        umh0.v=new View();android.util.DisplayMetrics.density=2.625f;
        ArrayList<cwm0> tabs=new ArrayList<>();for(int i=0;i<3;i++)tabs.add(new cwm0());
        ArrayList<Object> hits=new ArrayList<>();
        var g=NesGlass.tabs(tabs.get(0).a,tabs,null,hits::add);
        var s=new qji0(656,157).at(144,1852);
        var items=new tii0[]{new tii0(162,100,554,73),new tii0(162,100,102,73),new tii0(162,100,328,73)};
        assert !marker(items);
        s.children=()->{assert marker(items);};
        draw(g,s);assert g.usable && g.x+g.move.x==246 && g.cy+g.y==1925;
        assert g.pitch==226 && g.x+g.center(2)==698;
        assert !g.hit(246,2030)&&!g.hit(105,1925)&&g.hit(246,1925);
        assert !event(0,246,1925)&&event(2,472,1925)&&g.move.x+g.x==472;
        assert event(1,698,1925)&&hits.equals(List.of(tabs.get(2).a));
        settle(g);g.move.select(g.center(0),true);
        assert !event(0,246,1925)&&event(2,472,1925);
        ((z2q0)s.b).h.stale=true;
        assert event(1,698,1925)&&hits.size()==1;settle(g);
        ((z2q0)s.b).h.stale=false;
        assert !event(0,246,1925)&&event(2,472,1925);
        ((z2q0)s.b).n=false;settle(g);
        assert event(1,698,1925)&&hits.size()==1;
        ((z2q0)s.b).n=true;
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
    subprocess.run(['java','-Xverify:all','-ea','-cp',tmp+os.pathsep+cp,'Host',*re.findall(r'case "([^"]+)"',runtime.read_text())],check=True)
