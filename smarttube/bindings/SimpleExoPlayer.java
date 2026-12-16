package com.google.android.exoplayer2;
public class SimpleExoPlayer {
    public native long getDuration();
    public native long getCurrentPosition();
    public native int getPlaybackState();
    public native boolean getPlayWhenReady();
    public native PlaybackParameters getPlaybackParameters();
}
