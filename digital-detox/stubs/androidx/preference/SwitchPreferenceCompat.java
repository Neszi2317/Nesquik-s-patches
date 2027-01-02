package androidx.preference;

public class SwitchPreferenceCompat extends Preference {
  public SwitchPreferenceCompat(android.content.Context c) {
    super(c);
  }

  public void setChecked(boolean value) {
    throw new AssertionError();
  }
}
