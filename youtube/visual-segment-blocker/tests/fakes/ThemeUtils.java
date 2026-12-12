package app.morphe.extension.shared.theme;
public class ThemeUtils {
    public static boolean dark = true;
    public static int getDialogBackgroundColor() { return dark ? 0xFF080808 : 0xFFFFFFFF; }
    public static int getAppForegroundColor() { return dark ? 0xFFFFFFFF : 0xFF000000; }
}
