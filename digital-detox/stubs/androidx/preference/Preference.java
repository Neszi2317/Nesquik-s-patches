package androidx.preference;

import android.content.Context;
import android.content.Intent;
import android.util.AttributeSet;

/** Compile-only binding. Digital Detox supplies the AndroidX implementation. */
public class Preference {
  public Preference(Context context, AttributeSet attrs) {}

  public void setIntent(Intent intent) {
    throw new AssertionError();
  }

  public Preference(Context c) {}

  public interface OnPreferenceChangeListener {
    boolean onPreferenceChange(Preference p, Object value);
  }

  public interface OnPreferenceClickListener {
    boolean onPreferenceClick(Preference p);
  }

  public void setOnPreferenceChangeListener(OnPreferenceChangeListener l) {
    throw new AssertionError();
  }

  public void setOnPreferenceClickListener(OnPreferenceClickListener l) {
    throw new AssertionError();
  }

  public void setTitle(CharSequence v) {
    throw new AssertionError();
  }

  public void setSummary(CharSequence v) {
    throw new AssertionError();
  }

  public void setPersistent(boolean v) {
    throw new AssertionError();
  }

  public void setEnabled(boolean v) {
    throw new AssertionError();
  }

  public void setVisible(boolean v) {
    throw new AssertionError();
  }

  public void setIconSpaceReserved(boolean v) {
    throw new AssertionError();
  }

  public void setSelectable(boolean v) {
    throw new AssertionError();
  }

  public void setKey(String v) {
    throw new AssertionError();
  }
}
