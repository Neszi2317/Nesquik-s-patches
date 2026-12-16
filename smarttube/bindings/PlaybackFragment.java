package com.liskovsoft.smartyoutubetv2.tv.ui.playback;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
public class PlaybackFragment {
    public native android.view.View getSurfaceView();
    public native void setPositionMs(long position);
    public native Video getVideo();
}
