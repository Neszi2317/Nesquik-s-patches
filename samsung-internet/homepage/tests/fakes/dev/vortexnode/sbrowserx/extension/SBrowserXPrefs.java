package dev.vortexnode.sbrowserx.extension;
import android.content.Context;

public class SBrowserXPrefs {
    private static Context app = new Context();
    public static boolean enabled = true;
    public static Context getAppContext() { return app; }
    public static boolean isStartPageEnabled(Context context) { return enabled; }
    public static void setStartPageEnabled(Context context, boolean value) { enabled = value; }
    public static String getStartPageStartupMode(Context context) { return "clean_start_page"; }
}
