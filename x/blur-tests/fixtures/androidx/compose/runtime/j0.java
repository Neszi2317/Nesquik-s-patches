package androidx.compose.runtime;
import kotlin.jvm.functions.Function0;
public final class j0 {
 private final Function0<?> fallback;
 public j0(Function0<?> f, byte flags){fallback=f;}
 public i.Provided a(Object value){return new i.Provided(this,value);}
 Object fallback(){return fallback.invoke();}
}
