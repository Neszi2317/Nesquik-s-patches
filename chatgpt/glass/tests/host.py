"""Run production draw/gesture code with a fake host. No Android execution or real GPU."""
import json, os, sys, re, tempfile, subprocess
from pathlib import Path
src=Path(__file__).resolve().parents[1]
tools=Path(sys.argv[1]).resolve()
cp=os.pathsep.join(str(tools/name) for name in ['android.jar','kotlin-stdlib-2.4.jar'])
fakes={
'os.Build':'public class Build {public static class VERSION {public static int SDK_INT=37;}}',
'animation.ValueAnimator':'public class ValueAnimator {public static boolean areAnimatorsEnabled(){return true;}}',
'util.DisplayMetrics':'public class DisplayMetrics {public float density=1;}',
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
public int canceled,rtl; public Runnable scheduled;
public android.content.Context getContext(){return null;}
public android.content.res.Resources getResources(){return new android.content.res.Resources();}
public int getLayoutDirection(){return rtl;}public boolean isAttachedToWindow(){return true;}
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
class gzr0 {public long U(long p){return 0;} }
class z2q0 implements gu50 { public gzr0 h=new gzr0(); public boolean n=true; }
class qji0 {
    int w,h,count; j08 ctx=new j08();public gu50 b=new z2q0();
    qji0(int w,int h){this.w=w;this.h=h;}
    public void a(){count++;}
    public long n(){return ((long)Float.floatToIntBits(w)<<32)|Float.floatToIntBits(h);}
    public j08 U0(){return ctx;}
}
class dmo1 { public static a3q0 o(a3q0 mod,Function1<?,?> block){return mod;} }
class umh0 { static View v=new View(); public static View X(c4z node){return v;} }
class ykh { public static void E(gu50 drawNode){} }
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
    static void draw(NesGlass g,int w,int h){
        var s=new qji0(w,h);Canvas orig=s.ctx.h.a;g.invoke(s);
        assert s.count==1 && orig==s.ctx.h.a && orig.count==1;
        assert g.group==-1||g.usable;
    }
    public static void main(String[] args) {
        for(int rtl=0;rtl<=1;rtl++) for(int n=2;n<=7;n++){
            umh0.v=new View();umh0.v.rtl=rtl;
            ArrayList<cwm0> tabs=new ArrayList<>();for(int i=0;i<n;i++)tabs.add(new cwm0());
            ArrayList<Object> hits=new ArrayList<>();
            var g=NesGlass.tabs(tabs.get(0).a,tabs,null,hits::add);
            draw(g,100*n,60);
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
            assert hits.size()==1 && g.move.x==b;
            assert !event(0,20,30);assert event(5,20,30);assert event(1,20,30);settle(g);
            assert g.board.options.dialogs==1 && hits.size()==1;
        }
        System.out.println("12 tab layouts: release only, reverse, cancel, vertical, tap delegation, settings, idle OK");
        umh0.v=new View();var src=NesGlass.match("ConversationMessageList");draw(src,380,800);
        for(String tag:args){
            var g=NesGlass.match(tag);assert g!=null;
            if(g.group==-1||g.kind==NesGlass.CONTEXT)continue;
            int w=g.kind==NesGlass.PANEL||g.kind==NesGlass.CAPSULE?300:48;
            draw(g,w,48);assert g.board.scene(g)==src;
            g.board.contact=new java.lang.ref.WeakReference<>(g);
            g.move.pressed=true;g.board.wake();settle(g);assert g.move.lift==1;
            g.move.pressed=false;g.board.wake();settle(g);assert g.move.lift==0;
            ((z2q0)g.node).n=false;
            System.out.println(tag+" draw and spring OK (fake host)");
        }
        assert NesGlass.match("DotsAvatarRenderer")==null && NesGlass.match("MessageListItemImpl")==null;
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
