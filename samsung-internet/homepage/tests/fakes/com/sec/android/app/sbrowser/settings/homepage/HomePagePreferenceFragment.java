package com.sec.android.app.sbrowser.settings.homepage;

import android.content.Context;
import androidx.preference.PreferenceScreen;
import com.sec.android.app.sbrowser.settings.CheckBoxPreferenceRadio;
import fr.nesquik.sbrowser.homepage.Homepage;

public class HomePagePreferenceFragment {
    public int pinned_index;
    private final Context context;
    private final PreferenceScreen screen = new PreferenceScreen();

    public HomePagePreferenceFragment(Context context) {
        this.context = context;
        screen.addPreference(new CheckBoxPreferenceRadio(context, "Stock", "quick_access", getClass()));
        var custom = new CheckBoxPreferenceRadio(context, "Custom page", "other_page", getClass());
        custom.setOrder(1);
        screen.addPreference(custom);
    }

    public Context getContext() { return context; }
    public PreferenceScreen getPreferenceScreen() { return screen; }
    public void updateSummaryAndGui(int index) {
        CheckBoxPreferenceRadio custom = screen.findPreference("other_page");
        custom.setChecked(index == 1);
        Homepage.updateSettings(this);
    }
}
