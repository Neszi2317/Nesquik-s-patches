package app.morphe.extension.youtube.patches;
public class VideoInformation {
    public static native long localPlaybackTime();
    public static native String getLoadedVideoId();
    public static native float getPlaybackSpeed();
    public static native long getVideoLength();
    public static native boolean isLiveStream();
    public static native boolean seekTo(long target);
}
