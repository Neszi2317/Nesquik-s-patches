package androidx.preference;

public abstract class PreferenceFragmentCompat extends androidx.fragment.app.Fragment {
  public abstract void onCreatePreferences(android.os.Bundle b, String key);

  public PreferenceManager getPreferenceManager() {
    throw new AssertionError();
  }

  public void setPreferenceScreen(PreferenceScreen s) {
    throw new AssertionError();
  }
}
