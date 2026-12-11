package app.morphe.extension.youtube.addon;
import java.util.function.*;
public class AddOnApi {
    public static Runnable start;
    public static Consumer<String> id;
    public static LongConsumer tick;
    public static Consumer<Object> state;
    public static void addNewVideoStartedListener(Runnable f){start=f;}
    public static void addVideoIdListener(Consumer<String> f){id=f;}
    public static void addVideoTimeListener(LongConsumer f){tick=f;}
    public static void addVideoStateListener(Consumer<Object> f){state=f;}
}
