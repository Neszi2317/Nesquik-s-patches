package androidx.preference;

public class PreferenceScreen extends Preference {
    public <T extends Preference> T findPreference(CharSequence key) {
        throw new UnsupportedOperationException();
    }

    public boolean addPreference(Preference preference) { throw new UnsupportedOperationException(); }
}
