package app.morphe.extension.youtube.addon;
import java.util.function.*;
public class AddOnApi {
    public static native void addVideoIdListener(Consumer<String> listener);
    public static native void addNewVideoStartedListener(Runnable listener);
    public static native void addVideoTimeListener(LongConsumer listener);
    public static native void addVideoStateListener(Consumer<Object> listener);
}
