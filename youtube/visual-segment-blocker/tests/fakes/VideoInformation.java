package app.morphe.extension.youtube.patches;
public class VideoInformation {
    public static long time;
    public static String id="";
    public static float speed=1;
    public static long localPlaybackTime(){return time;}
    public static float getPlaybackSpeed(){return speed;}
    public static String getLoadedVideoId(){return id;}
    public static long length=60000, requested;
    public static int calls;
    public static boolean live, reject, crash, delayed;
    public static long getVideoLength(){return length;}
    public static boolean isLiveStream(){return live;}
    public static boolean seekTo(long target){
        calls++;
        requested=target;
        if(crash) throw new IllegalStateException();
        if(reject) return false;
        fr.nesquik.visual.Blocker.seek(target);
        if(!delayed) time=target;
        app.morphe.extension.youtube.addon.AddOnApi.tick.accept(time);
        return true;
    }
}
