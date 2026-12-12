package fr.nesquik.tv;

import android.content.Context;
import android.content.SharedPreferences;

final class Store {
    static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("nesquik.tv.segments.v1", Context.MODE_PRIVATE);
    }
    static String key(String id) { return "video."+id; }

    static Policy load(SharedPreferences prefs, String id) {
        Segments list = Segments.EMPTY;
        if (prefs.getBoolean("enabled",true) && Segments.valid(id)) {
            list = Segments.parse(prefs.getString(key(id),""));
        }
        return new Policy(list,prefs.getInt("margin",250));
    }

    static void save(SharedPreferences prefs, String id, String input, boolean enabled, boolean reviewed, int margin) {
        if (!Segments.valid(id) || margin < 0 || margin > 10000) throw new IllegalArgumentException();
        String normalized = Segments.parse(input).toString();
        if (normalized.length() > 200000) throw new IllegalArgumentException("MAX");
        SharedPreferences.Editor change = prefs.edit().putBoolean("enabled",enabled).putInt("margin",margin);
        if (!reviewed && normalized.isEmpty()) change.remove(key(id));
        else change.putString(key(id),normalized);
        change.apply();
        fr.nesquik.sync.Cloud.changed();
    }
}
