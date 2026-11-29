package app.morphe.extension.shared;

public final class StringRef {
    public static String str(String key) {
        if (!key.equals("morphe_ask_summarize_title")) {
            throw new AssertionError("Unexpected string key " + key);
        }
        return "Résumé officiel";
    }
}
