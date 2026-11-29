package app.morphe.extension.shared;

import android.app.Activity;

public final class Utils {
    public static Runnable pending;

    public static void runOnMainThreadDelayed(Runnable action, long delayMs) {
        if (delayMs != 150 || pending != null) {
            throw new AssertionError("Unexpected Ask panel scheduling");
        }
        pending = action;
    }

    public static Activity getActivity() {
        return null;
    }

    public static void showSnackbarLong(String text) {
        throw new AssertionError(text);
    }
}
