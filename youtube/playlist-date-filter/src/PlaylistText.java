package fr.nesquik.playlistdate;

import org.json.JSONArray;
import org.json.JSONObject;

/** Decode YouTube renderer text without relying on Morphe's removed parseText method. */
public final class PlaylistText {
    private PlaylistText() {}

    public static String parse(JSONObject text) {
        if (text == null) return "";
        String simple = text.optString("simpleText", "");
        if (!simple.isEmpty()) return simple;
        JSONArray runs = text.optJSONArray("runs");
        if (runs == null) return "";
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < runs.length(); i++) {
            JSONObject run = runs.optJSONObject(i);
            if (run != null) out.append(run.optString("text", ""));
        }
        return out.toString();
    }
}
