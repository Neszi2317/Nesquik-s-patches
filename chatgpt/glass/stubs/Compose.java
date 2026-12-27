// Compile-only ABI for com.openai.chatgpt 1.2026.349 arm64 (2634921).
// None of these declarations may be packaged in the runtime extension.
import android.graphics.Canvas;
import android.view.View;
import kotlin.jvm.functions.Function1;
interface a3q0 {}
interface c4z {}
interface gu50 extends c4z {}
interface n3h {}
interface mqz {}
class cwm0 { public mqz a; }
class e33 implements n3h { public Canvas a; }
class j08 { public native n3h a(); }
class gzr0 { public native long U(long offset); }
class z2q0 implements c4z { public gzr0 h; public boolean n; }
class qji0 {
    public gu50 b;
    public native void a();
    public native long n();
    public native j08 U0();
}
class dmo1 { public static native a3q0 o(a3q0 modifier, Function1<?,?> block); }
class umh0 { public static native View X(c4z node); }
class ykh { public static native void E(gu50 drawNode); }
class eah1 { public static eah1 a; }

interface tii0 { boolean f(); long m(tii0 child,long offset); long e(); }
class y28 { public native Object invoke(); }
class xqw0 { public y28 a; public tii0[] b; }
class vqw0 extends z2q0 implements gu50 { public tii0 q; public xqw0 o; }
