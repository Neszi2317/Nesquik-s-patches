package androidx.compose.ui.graphics;

public final class n0 {
    public record Blurred(Object base, Object effect) {
       public Interactive T(androidx.compose.ui.input.pointer.z input){return new Interactive(this,input);}
    }
    public record Interactive(Blurred blur, androidx.compose.ui.input.pointer.z input) {}
    public static final class Layer {public Object effect; public void j(p value){effect=value;}}
    public static Object u(Object base,kotlin.jvm.functions.Function1<Object,Object> block){Layer layer=new Layer();block.invoke(layer);return new Blurred(base,layer.effect);}
    public static final Object b = new Object();
}
