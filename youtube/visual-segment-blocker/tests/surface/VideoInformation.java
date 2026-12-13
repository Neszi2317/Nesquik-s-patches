package app.morphe.extension.youtube.patches;
public class VideoInformation {
    public static android.media.MediaPlayer mp;
    public static String id="";
    public static float speed=1;
    public static long localPlaybackTime(){return mp==null?-1:mp.getCurrentPosition();}
    public static float getPlaybackSpeed(){return speed;}
    public static String getLoadedVideoId(){return id;}
    public static long getVideoLength(){return mp==null?0:mp.getDuration();}
    public static boolean isLiveStream(){return false;}
    public static boolean seekTo(long target){
        if(mp==null) return false;
        mp.seekTo(target,android.media.MediaPlayer.SEEK_CLOSEST);
        return true;
    }
}
