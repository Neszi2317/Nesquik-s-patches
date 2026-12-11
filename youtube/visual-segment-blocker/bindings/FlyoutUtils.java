package app.morphe.extension.youtube.patches.utils;
public class FlyoutUtils {
    public static native String getFlyoutVideoId();
    public static native void dismissFlyout();
    public static native int addFlyoutButton(Object menu, android.graphics.drawable.Drawable icon,
        String label, android.view.View.OnClickListener click, int index);
}
