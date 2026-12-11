package app.morphe.extension.youtube.patches;
public class VideoInformation {
    public static long time;
    public static String id="";
    public static float speed=1;
    public static long localPlaybackTime(){return time;}
    public static float getPlaybackSpeed(){return speed;}
    public static String getLoadedVideoId(){return id;}
}
