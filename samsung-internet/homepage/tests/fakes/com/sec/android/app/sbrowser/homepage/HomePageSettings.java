package com.sec.android.app.sbrowser.homepage;

import fr.nesquik.sbrowser.homepage.Homepage;

public class HomePageSettings {
    private static final HomePageSettings instance = new HomePageSettings();
    private String type = "quick_access";
    private String url = "internet-native://newtab/";
    public boolean changedByUser;

    public static HomePageSettings getInstance() { return instance; }
    public String getHomePageType() { return type; }
    public String getHomePage() { return url; }
    public void setHomepageTypeChangedByUser() { changedByUser = true; }

    public void setHomepageAsQuickAccess() {
        type = "quick_access";
        url = "internet-native://newtab/";
    }

    public void setCustom(String value) {
        Homepage.updateCustomPage("other_page");
        type = "other_page";
        url = value;
    }
}
