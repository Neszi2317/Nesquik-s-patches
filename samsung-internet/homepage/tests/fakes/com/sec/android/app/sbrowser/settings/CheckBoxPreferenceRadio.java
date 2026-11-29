package com.sec.android.app.sbrowser.settings;

import android.content.Context;
import android.view.View;
import androidx.preference.Preference;

public class CheckBoxPreferenceRadio extends Preference {
    public final String title;
    public boolean checked;
    public View.OnClickListener gear;

    public CheckBoxPreferenceRadio(Context context, String title, String key, Class<?> owner) {
        super(key);
        this.title = title;
    }

    public void setChecked(boolean value) { checked = value; }
    public void setDivideVisibility(boolean visible) {}
    public void setOnIconClickListener(View.OnClickListener listener) { gear = listener; }
    public void setPreferenceSummary(String summary) {}
    public void setQuickAccessImageView(boolean enabled) {}
    public void setTintOfImageView(boolean enabled) {}
    public void setVisibilityOfImageView(boolean visible) {}
}
