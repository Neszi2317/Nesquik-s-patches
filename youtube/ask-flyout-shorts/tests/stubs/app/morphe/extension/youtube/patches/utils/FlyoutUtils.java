package app.morphe.extension.youtube.patches.utils;

public final class FlyoutUtils {
    public static boolean shorts;
    public static boolean dismissed;

    public static boolean isShortsFeedMenu() {
        return shorts;
    }

    public static void dismissFlyout() {
        dismissed = true;
    }

    public static String getFlyoutVideoId() {
        return "abcdefghijk";
    }
}
