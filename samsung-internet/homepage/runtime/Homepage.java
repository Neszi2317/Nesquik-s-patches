// SPDX-License-Identifier: MPL-2.0
package fr.nesquik.sbrowser.homepage;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;
import com.sec.android.app.sbrowser.homepage.HomePageSettings;
import com.sec.android.app.sbrowser.settings.CheckBoxPreferenceRadio;
import com.sec.android.app.sbrowser.settings.homepage.HomePagePreferenceFragment;
import dev.vortexnode.sbrowserx.extension.SBrowserXHooks;
import dev.vortexnode.sbrowserx.extension.SBrowserXNativeStartPageView;
import dev.vortexnode.sbrowserx.extension.SBrowserXPrefs;
import dev.vortexnode.sbrowserx.extension.SBrowserXStrings;

import java.util.ArrayList;
import java.util.Map;
import java.util.WeakHashMap;

public final class Homepage {
    private static final String QUICK_ACCESS = "quick_access";
    private static final String CUSTOM_PAGE = "other_page";
    private static final String SBROWSERX_PAGE = "nesquik_sbrowserx_homepage";

    // Accessed by the homepage settings fragment and Quick Access view on the UI thread.
    private static final Map<ViewGroup, StockLayout> layouts = new WeakHashMap<>();

    private Homepage() {}

    private static String samsungTitle(Context context) {
        return isFrench(context) ? "Page d’accueil Samsung" : "Samsung Homepage";
    }

    private static String sbrowserxTitle(Context context) {
        return isFrench(context) ? "Page d’accueil SBrowserX" : SBrowserXStrings.get(SBrowserXStrings.SP_TITLE);
    }

    private static boolean isFrench(Context context) {
        return "fr".equals(context.getResources().getConfiguration().getLocales().get(0).getLanguage());
    }

    public static String radioTitle(Context context, String title, String key, Class<?> owner) {
        return owner == HomePagePreferenceFragment.class && QUICK_ACCESS.equals(key)
                ? samsungTitle(context) : title;
    }

    public static void updateSettings(HomePagePreferenceFragment fragment) {
        Context context = fragment.getContext();
        PreferenceScreen screen = fragment.getPreferenceScreen();
        if (context == null || screen == null) return;
        CheckBoxPreferenceRadio samsung = screen.findPreference(QUICK_ACCESS);
        CheckBoxPreferenceRadio custom = screen.findPreference(CUSTOM_PAGE);
        if (samsung == null || custom == null) return;

        CheckBoxPreferenceRadio sbrowserx = screen.findPreference(SBROWSERX_PAGE);
        if (sbrowserx == null) {
            sbrowserx = new CheckBoxPreferenceRadio(context, sbrowserxTitle(context),
                    SBROWSERX_PAGE, HomePagePreferenceFragment.class);
            sbrowserx.setPersistent(false);
            // The Samsung fragment addresses its own two rows by index.
            sbrowserx.setOrder(custom.getOrder() + 1);
            sbrowserx.setPreferenceSummary(SBrowserXStrings.get(SBrowserXStrings.SP_SUMMARY));
            sbrowserx.setQuickAccessImageView(true);
            sbrowserx.setVisibilityOfImageView(true);
            sbrowserx.setTintOfImageView(true);
            sbrowserx.setDivideVisibility(false);
            sbrowserx.setOnIconClickListener(v -> SBrowserXHooks.openStartPageSettingsFromHomepage(fragment));
            screen.addPreference(sbrowserx);
        }
        custom.setDivideVisibility(true);

        String type = HomePageSettings.getInstance().getHomePageType();
        boolean selectedQuickAccess = QUICK_ACCESS.equals(type);
        boolean selectedSBrowserX = selectedQuickAccess && usesSBrowserX(context);
        samsung.setChecked(selectedQuickAccess && !selectedSBrowserX);
        sbrowserx.setChecked(selectedSBrowserX);
        if (selectedQuickAccess || CUSTOM_PAGE.equals(type) || "current_page".equals(type)) {
            custom.setChecked(!selectedQuickAccess);
        }
    }

    public static boolean selectQuickAccessPage(HomePagePreferenceFragment fragment, Preference preference) {
        String key = preference.getKey();
        boolean sbrowserx = SBROWSERX_PAGE.equals(key);
        if (!sbrowserx && !QUICK_ACCESS.equals(key)) return false;

        Context context = fragment.getContext();
        if (context == null) return false;
        SBrowserXPrefs.setStartPageEnabled(context, sbrowserx);
        HomePageSettings settings = HomePageSettings.getInstance();
        settings.setHomepageTypeChangedByUser();
        settings.setHomepageAsQuickAccess();
        fragment.updateSummaryAndGui(fragment.pinned_index);
        refreshQuickAccess();
        return true;
    }

    public static void updateCustomPage(String type) {
        if (!CUSTOM_PAGE.equals(type) && !"current_page".equals(type)) return;
        Context context = SBrowserXPrefs.getAppContext();
        if (context == null || !SBrowserXPrefs.isStartPageEnabled(context)) return;
        SBrowserXPrefs.setStartPageEnabled(context, false);
        refreshQuickAccess();
    }

    private static void refreshQuickAccess() {
        SBrowserXHooks.syncStartPageWindowBackdrop(false);
        for (ViewGroup page : new ArrayList<>(layouts.keySet())) {
            if (page != null && page.isAttachedToWindow()) {
                SBrowserXNativeStartPageView.syncOnQuickAccessView(page);
            }
        }
    }

    public static boolean usesSBrowserX(Context context) {
        if (context == null || !SBrowserXPrefs.isStartPageEnabled(context)) return false;
        String type = HomePageSettings.getInstance().getHomePageType();
        return !CUSTOM_PAGE.equals(type) && !"current_page".equals(type);
    }

    public static boolean usesSBrowserX() {
        return usesSBrowserX(SBrowserXPrefs.getAppContext());
    }

    public static String startupMode(Context context) {
        return usesSBrowserX(context) ? SBrowserXPrefs.getStartPageStartupMode(context) : "last_tab";
    }

    public static String formatSummary(String stockSummary) {
        Context context = SBrowserXPrefs.getAppContext();
        if (context == null || !QUICK_ACCESS.equals(HomePageSettings.getInstance().getHomePageType())) {
            return stockSummary;
        }
        return usesSBrowserX(context) ? sbrowserxTitle(context) : samsungTitle(context);
    }

    public static boolean prepareQuickAccess(ViewGroup page) {
        if (page == null) return false;
        StockLayout state = layouts.computeIfAbsent(page, key -> new StockLayout());
        if (!usesSBrowserX(page.getContext())) {
            state.restore(page);
            return false;
        }
        state.capture(page);
        return true;
    }

    public static void forgetQuickAccess(ViewGroup page) {
        layouts.remove(page);
    }

    private static final class StockLayout {
        private Drawable background;
        private final Map<View, StockChild> children = new WeakHashMap<>();
        private boolean captured;

        void capture(ViewGroup page) {
            if (!captured) {
                background = page.getBackground();
                captured = true;
            }
            for (int i = 0; i < page.getChildCount(); i++) {
                View child = page.getChildAt(i);
                if (!(child instanceof SBrowserXNativeStartPageView)) {
                    children.computeIfAbsent(child, StockChild::new);
                }
            }
        }

        void restore(ViewGroup page) {
            if (!captured) return;
            for (int i = page.getChildCount() - 1; i >= 0; i--) {
                View child = page.getChildAt(i);
                if (child instanceof SBrowserXNativeStartPageView) {
                    page.removeViewAt(i);
                } else {
                    StockChild original = children.get(child);
                    if (original != null) original.restore(child);
                }
            }
            page.setBackground(background);
            children.clear();
            background = null;
            captured = false;
        }
    }

    private static final class StockChild {
        private final float alpha;
        private final int accessibility;
        private final int focusability;

        StockChild(View view) {
            alpha = view.getAlpha();
            accessibility = view.getImportantForAccessibility();
            focusability = view instanceof ViewGroup ? ((ViewGroup) view).getDescendantFocusability() : 0;
        }

        void restore(View view) {
            view.setAlpha(alpha);
            view.setImportantForAccessibility(accessibility);
            if (view instanceof ViewGroup) ((ViewGroup) view).setDescendantFocusability(focusability);
        }
    }
}
