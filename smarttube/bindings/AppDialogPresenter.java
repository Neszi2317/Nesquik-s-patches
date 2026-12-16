package com.liskovsoft.smartyoutubetv2.common.app.presenters;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem;
public class AppDialogPresenter {
    public native void appendSingleButton(OptionItem item);
    public native void closeDialog();
    public native android.content.Context getContext();
}
