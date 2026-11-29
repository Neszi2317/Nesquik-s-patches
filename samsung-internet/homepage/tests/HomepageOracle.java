import android.graphics.drawable.Drawable;
import android.view.ViewGroup;
import com.sec.android.app.sbrowser.homepage.HomePageSettings;
import com.sec.android.app.sbrowser.settings.CheckBoxPreferenceRadio;
import com.sec.android.app.sbrowser.settings.homepage.HomePagePreferenceFragment;
import dev.vortexnode.sbrowserx.extension.SBrowserXHooks;
import dev.vortexnode.sbrowserx.extension.SBrowserXNativeStartPageView;
import dev.vortexnode.sbrowserx.extension.SBrowserXPrefs;
import fr.nesquik.sbrowser.homepage.Homepage;

public final class HomepageOracle {
    public static void main(String[] args) {
        var context = SBrowserXPrefs.getAppContext();
        var fragment = new HomePagePreferenceFragment(context);
        var screen = fragment.getPreferenceScreen();
        Homepage.updateSettings(fragment);
        Homepage.updateSettings(fragment);
        require(screen.size() == 3, "One new row after repeated updates");

        CheckBoxPreferenceRadio samsung = screen.findPreference("quick_access");
        CheckBoxPreferenceRadio custom = screen.findPreference("other_page");
        CheckBoxPreferenceRadio sbrowserx = screen.findPreference("nesquik_sbrowserx_homepage");
        require(!samsung.checked && sbrowserx.checked, "Fresh SBrowserX selection");
        require(sbrowseOrder(samsung, custom, sbrowserx), "Samsung indices preserved");
        sbrowserx.gear.onClick(null);
        require(SBrowserXHooks.opened == fragment, "SBrowserX settings gear");
        require(Homepage.radioTitle(context, "Accès rapide", "quick_access", fragment.getClass())
                .equals("Page d’accueil Samsung"), "French Samsung label");

        var nativePage = new ViewGroup(context);
        var samsungLayout = new ViewGroup(context);
        var background = new Drawable();
        nativePage.setBackground(background);
        samsungLayout.setAlpha(.8f);
        samsungLayout.setImportantForAccessibility(1);
        samsungLayout.setDescendantFocusability(131072);
        nativePage.addView(samsungLayout);
        SBrowserXNativeStartPageView.syncOnQuickAccessView(nativePage);
        require(nativePage.getChildCount() == 2 && samsungLayout.getAlpha() == 0f, "SBrowserX overlay shown");

        require(Homepage.selectQuickAccessPage(fragment, samsung), "Samsung click handled");
        require(samsung.checked && !sbrowserx.checked && !custom.checked, "Samsung is the only selected row");
        require(HomePageSettings.getInstance().changedByUser, "Factory default won't overwrite a user choice");
        require(nativePage.getChildCount() == 1 && nativePage.getChildAt(0) == samsungLayout,
                "Existing Samsung layout restored");
        require(samsungLayout.getAlpha() == .8f && samsungLayout.getImportantForAccessibility() == 1
                && samsungLayout.getDescendantFocusability() == 131072 && nativePage.getBackground() == background,
                "Samsung rendering, focus and accessibility restored");
        require(Homepage.startupMode(context).equals("last_tab"), "Samsung mode keeps normal startup");
        var reopened = new HomePagePreferenceFragment(context);
        Homepage.updateSettings(reopened);
        require(((CheckBoxPreferenceRadio) reopened.getPreferenceScreen().findPreference("quick_access")).checked,
                "Recreated settings reads the saved Samsung selection");
        require(Homepage.formatSummary("unused").equals("Page d’accueil Samsung"), "Samsung main settings summary");

        require(Homepage.selectQuickAccessPage(fragment, sbrowserx), "SBrowserX click handled");
        require(nativePage.getChildCount() == 2 && sbrowserx.checked && !samsung.checked, "SBrowserX reappears");
        require(Homepage.startupMode(context).equals("clean_start_page"), "SBrowserX startup option honored");
        require(!Homepage.selectQuickAccessPage(fragment, custom) && sbrowserx.checked,
                "Custom click passes through without changing the selection before URL confirmation");

        String url = "https://example.org/home?q=1";
        HomePageSettings.getInstance().setCustom(url);
        fragment.updateSummaryAndGui(1);
        require(custom.checked && !sbrowserx.checked && !samsung.checked, "Custom is the only selected row");
        require(nativePage.getChildCount() == 1, "Custom selection removes SBrowserX from existing native views");
        require(HomePageSettings.getInstance().getHomePage().equals(url) && Homepage.formatSummary(url).equals(url),
                "Custom URL unchanged");
        SBrowserXPrefs.enabled = true; // SBrowserX 1.4.1 could save a custom URL with this flag still true.
        require(!Homepage.usesSBrowserX(context), "Pre-existing custom URLs win over the old SBrowserX flag");
        require(Homepage.startupMode(context).equals("last_tab"), "Custom homepage isn't overridden on startup");
        require(Homepage.selectQuickAccessPage(fragment, samsung), "Custom-to-Samsung switch");
        require(HomePageSettings.getInstance().getHomePage().equals("internet-native://newtab/"), "Native URL restored");
        System.out.println("Pass: three choices, recreated settings, switching overlays, radio state, gear, custom URL and startup.");
    }

    private static boolean sbrowseOrder(CheckBoxPreferenceRadio samsung, CheckBoxPreferenceRadio custom,
            CheckBoxPreferenceRadio sbrowserx) {
        return samsung.getOrder() < custom.getOrder() && custom.getOrder() < sbrowserx.getOrder();
    }

    private static void require(boolean result, String test) {
        if (!result) throw new AssertionError(test);
    }
}
