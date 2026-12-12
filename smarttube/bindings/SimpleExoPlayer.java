package com.google.android.exoplayer2;
public class SimpleExoPlayer {
    public native long getCurrentPosition();
    public native int getPlaybackState();
    public native boolean getPlayWhenReady();
    public native PlaybackParameters getPlaybackParameters();
}
