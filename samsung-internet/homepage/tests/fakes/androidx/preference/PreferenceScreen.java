package androidx.preference;

import java.util.LinkedHashMap;
import java.util.Map;

public class PreferenceScreen extends Preference {
    private final Map<String, Preference> rows = new LinkedHashMap<>();

    public PreferenceScreen() { super("screen"); }
    @SuppressWarnings("unchecked")
    public <T extends Preference> T findPreference(CharSequence key) { return (T) rows.get(key.toString()); }
    public boolean addPreference(Preference row) { return rows.putIfAbsent(row.getKey(), row) == null; }
    public int size() { return rows.size(); }
}
