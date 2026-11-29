package dev.vortexnode.sbrowserx.extension;

public class SBrowserXHooks {
    public static Object opened;
    public static void openStartPageSettingsFromHomepage(Object fragment) { opened = fragment; }
    public static void syncStartPageWindowBackdrop(boolean visible) {}
}
