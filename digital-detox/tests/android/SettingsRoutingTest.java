package fr.nesquik.detox;

import static org.junit.Assert.*;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.AssetManager;
import android.content.res.Resources;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.preference.Preference;
import androidx.preference.PreferenceManager;
import androidx.preference.PreferenceScreen;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 37, manifest = Config.NONE, qualifiers = "fr")
public class SettingsRoutingTest {
  @Test
  public void originalSettingsClick() throws Exception {
    clickAndOpen("com.urbandroid.ddc");
  }

  @Test
  public void clonedSettingsClick() throws Exception {
    org.junit.Assume.assumeNotNull(System.getProperty("com.urbandroid.ddc.morphe"));
    clickAndOpen("com.urbandroid.ddc.morphe");
  }

  private static void clickAndOpen(String installedPackage) throws Exception {
    try (ActivityController<Activity> source = Robolectric.buildActivity(Activity.class).setup()) {
      Activity activity = source.get();
      String apk = System.getProperty(installedPackage);
      assertNotNull("Provide the patched APK for " + installedPackage, apk);
      AssetManager assets = AssetManager.class.getDeclaredConstructor().newInstance();
      int cookie =
          (int) AssetManager.class.getMethod("addAssetPath", String.class).invoke(assets, apk);
      assertTrue(cookie > 0);
      Resources base = activity.getResources();
      Resources packaged = new Resources(assets, base.getDisplayMetrics(), base.getConfiguration());
      Context context =
          new ContextThemeWrapper(activity, android.R.style.Theme_DeviceDefault_Settings) {
            @Override
            public String getPackageName() {
              return installedPackage;
            }

            @Override
            public Resources getResources() {
              return packaged;
            }

            @Override
            public AssetManager getAssets() {
              return assets;
            }
          };
      int settings = packaged.getIdentifier("settings_main", "xml", "com.urbandroid.ddc");
      if (settings == 0)
        settings = packaged.getIdentifier("settings_main", "xml", installedPackage);
      assertNotEquals(0, settings);
      PreferenceScreen screen =
          new PreferenceManager(context).inflateFromResource(context, settings, null);
      Preference row = screen.findPreference("nesquik_detox_sync");
      assertNotNull(row);
      row.performClick();
      Intent launched = Shadows.shadowOf(activity).getNextStartedActivity();
      assertNotNull(launched);
      assertEquals(
          new ComponentName(installedPackage, Devices.class.getName()), launched.getComponent());
      try (ActivityController<Devices> panel =
          Robolectric.buildActivity(Devices.class, launched)) {
        Activity a=panel.get();
        AssetManager.class.getMethod("addAssetPath",String.class).invoke(a.getAssets(),apk);
        int theme=a.getResources().getIdentifier("DDCTheme.toolbar","style","com.urbandroid.ddc");
        assertNotEquals(0,theme); a.setTheme(theme); panel.setup();
        org.robolectric.shadows.ShadowLooper.idleMainLooper(500,java.util.concurrent.TimeUnit.MILLISECONDS);
        assertEquals("Synchronisation des appareils", panel.get().getTitle());
        assertTrue(
            containsText(
                panel.get().findViewById(android.R.id.content), "Synchroniser les sessions"));
        assertTrue(containsText(a.findViewById(android.R.id.content),"Associer un appareil"));
        checkScope(a);
      }
    }
  }

  private static void checkScope(Activity a) {
    Store s=Store.get(a);
    s.set("enabled","1");s.set("self","test-a");s.set("peer","test-b");
    try {
      com.google.android.material.dialog.MaterialAlertDialogBuilder b =
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(a);
      b.setTitle("Détox").setMessage("Confirmation native");
      boolean[] local={false};
      b.setPositiveButton(android.R.string.ok,Scope.decorate(b,(d,w)->local[0]=Scope.localOnly()));
      b.setNegativeButton(android.R.string.cancel,null);
      androidx.appcompat.app.AlertDialog dialog=b.show();
      View decor=dialog.getWindow().getDecorView();
      assertTrue(containsText(decor,"Confirmation native"));
      assertTrue(containsText(decor,"Cet appareil uniquement"));
      assertTrue(containsText(decor,"Les deux appareils"));
      java.util.ArrayList<View> found=new java.util.ArrayList<>();
      decor.findViewsWithText(found,"Cet appareil uniquement",View.FIND_VIEWS_WITH_TEXT);
      assertFalse(found.isEmpty());
      found.get(0).performClick();
      dialog.getButton(-1).performClick();
      org.robolectric.shadows.ShadowLooper.idleMainLooper(250,java.util.concurrent.TimeUnit.MILLISECONDS);
      assertTrue(local[0]); assertFalse(Scope.localOnly());
    } finally {s.db.delete("cfg",null,null);}
  }

  private static boolean containsText(View view, String text) {
    if (view instanceof TextView && text.contentEquals(((TextView) view).getText())) return true;
    if (view instanceof ViewGroup) {
      ViewGroup group = (ViewGroup) view;
      for (int i = 0; i < group.getChildCount(); i++)
        if (containsText(group.getChildAt(i), text)) return true;
    }
    return false;
  }
}
