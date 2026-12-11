package app.morphe.extension.youtube.patches;
public class VideoInformation {
    public static android.media.MediaPlayer mp;
    public static String id="";
    public static float speed=1;
    public static long localPlaybackTime(){return mp==null?-1:mp.getCurrentPosition();}
    public static float getPlaybackSpeed(){return speed;}
    public static String getLoadedVideoId(){return id;}
}
