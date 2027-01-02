package fr.nesquik.detox;

import android.content.*;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentFactory;
import androidx.preference.*;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.urbandroid.ddc.service.ChallengeService;
import com.urbandroid.ddc.view.ToolbarUtil;
import java.text.DateFormat;
import java.util.Date;

/** One permanent pair, with all mutations checked again when the dialog is confirmed. */
public final class Devices extends AppCompatActivity {
  private Store s;
  private PreferenceScreen list;
  private SwitchPreferenceCompat toggle;
  private Preference defaults, peer, pair, test, remove, battery;
  private final Handler timer = new Handler(Looper.getMainLooper());
  private final Runnable tick =
      new Runnable() {
        public void run() {
          refresh();
          timer.postDelayed(this, 3000);
        }
      };

  public static final class Panel extends PreferenceFragmentCompat {
    @Override
    public void onCreatePreferences(Bundle state, String key) {
      PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(requireContext());
      setPreferenceScreen(screen);
      ((Devices) requireActivity()).populate(screen);
    }
  }

  private <T extends Preference> T row(T entry, String key, String title) {
    entry.setPersistent(false);
    entry.setKey("nesquik.sync." + key);
    entry.setTitle(title);
    entry.setIconSpaceReserved(false);
    list.addPreference(entry);
    return entry;
  }

  private Preference action(String key, String title, Runnable run) {
    Preference p = row(new Preference(this), key, title);
    p.setOnPreferenceClickListener(
        v -> {
          if (!locked()) run.run();
          refresh();
          return true;
        });
    return p;
  }

  private String t(String en, String fr) {
    return Ui.t(this, en, fr);
  }

  private void toast(String message) {
    Toast.makeText(this, message, Toast.LENGTH_LONG).show();
  }

  private boolean locked() {
    return locked(this);
  }

  static boolean locked(Context c) {
    try {
      return ChallengeService.isRunning() || Engine.current(c) != null;
    } catch (RuntimeException | LinkageError unavailable) {
      return true;
    }
  }

  @Override
  protected void onCreate(Bundle state) {
    // Inflate Digital Detox's own settings layout. Only this activity substitutes its preferences.
    getSupportFragmentManager()
        .setFragmentFactory(
            new FragmentFactory() {
              @Override
              public Fragment instantiate(ClassLoader loader, String name) {
                if ("com.urbandroid.ddc.activity.SettingsActivity$PrefsFragment".equals(name))
                  return new Panel();
                return super.instantiate(loader, name);
              }
            });
    super.onCreate(state);
    if (Build.VERSION.SDK_INT < 26 || (isInMultiWindowMode() && ChallengeService.isRunning())) {
      finish();
      return;
    }
    s = Store.get(this);
    int layout = getResources().getIdentifier("activity_settings", "layout", getPackageName());
    if (layout == 0)
      layout = getResources().getIdentifier("activity_settings", "layout", "com.urbandroid.ddc");
    setTitle(Ui.title(this));
    setContentView(layout);
    ToolbarUtil.apply(this);
    if (getSupportActionBar() != null) getSupportActionBar().setDisplayHomeAsUpEnabled(true);
  }

  private void populate(PreferenceScreen screen) {
    list = screen;
    toggle =
        row(
            new SwitchPreferenceCompat(this),
            "enabled",
            t("Sync sessions", "Synchroniser les sessions"));
    toggle.setOnPreferenceChangeListener(
        (p, value) -> {
          if (locked() || s.get("self").isEmpty()) return false;
          change(Boolean.TRUE.equals(value));
          refresh();
          return true;
        });
    defaults =
        action(
            "defaults",
            t("Manual sessions", "Détox manuelles"),
            () -> {
              new MaterialAlertDialogBuilder(this)
                  .setTitle(t("Default selection", "Choix présélectionné"))
                  .setSingleChoiceItems(
                      new String[] {Scope.label(this, false), Scope.label(this, true)},
                      "1".equals(s.get("manualLocal")) ? 1 : 0,
                      (d, i) -> {
                        if (!locked() && s.enabled()) s.set("manualLocal", i == 1 ? "1" : "0");
                        d.dismiss();
                        refresh();
                      })
                  .setNegativeButton(android.R.string.cancel, null)
                  .show();
            });
    row(new PreferenceCategory(this), "devices", t("Paired devices", "Appareils associés"));
    peer = row(new Preference(this), "peer", t("No device", "Aucun appareil"));
    peer.setSelectable(false);
    pair = action("pair", t("Pair a device", "Associer un appareil"), this::choose);
    test = action("test", t("Check connection", "Vérifier la connexion"), this::ping);
    remove =
        action(
            "remove",
            t("Unpair", "Dissocier"),
            () ->
                new MaterialAlertDialogBuilder(this)
                    .setMessage(
                        t(
                            "Remove this pairing locally?",
                            "Supprimer cette association sur cet appareil ?"))
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(
                        android.R.string.ok,
                        (d, i) -> {
                          if (locked()) return;
                          String self = s.get("self");
                          change(false);
                          s.remove(s.get("peer"));
                          s.db.delete("cfg", null, null);
                          try {
                            Identity.forget(self);
                          } catch (Exception ignored) {
                          }
                          refresh();
                        })
                    .show());
    row(
        new PreferenceCategory(this),
        "background",
        t("Background reception", "Réception en arrière-plan"));
    battery =
        action(
            "battery",
            t("Battery settings", "Réglages de batterie"),
            () -> {
              try {
                startActivity(
                    new Intent(
                        android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
              } catch (RuntimeException ignored) {
                toast(t("Open Android settings", "Ouvre les paramètres Android"));
              }
            });
  }

  private void refresh() {
    if (toggle == null) return;
    boolean paired = !s.get("self").isEmpty(), enabled = s.enabled(), locked = locked();
    toggle.setEnabled(paired && !locked);
    toggle.setChecked(enabled);
    defaults.setVisible(paired);
    defaults.setEnabled(enabled && !locked);
    defaults.setSummary(
        Scope.label(this, "1".equals(s.get("manualLocal")))
            + t(
                " by default. Choose again each time.",
                " par défaut. Modifiable à chaque lancement."));
    pair.setVisible(!paired);
    pair.setEnabled(!locked);
    test.setVisible(paired);
    peer.setVisible(paired);
    remove.setVisible(paired);
    remove.setEnabled(!locked);
    battery.setEnabled(!locked);
    battery.setSummary(
        getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName())
            ? t("Unrestricted", "Sans restriction")
            : t(
                "Allow unrestricted use to receive sessions with the screen off.",
                "Autorise la batterie sans restriction pour recevoir les détox écran éteint."));
    test.setEnabled(enabled && !locked);
    String text =
        !enabled
            ? t("Off", "Désactivée")
            : Stream.live
                ? t("Relay connected", "Relais connecté")
                : t("Waiting for relay", "En attente du relais");
    if (locked)
      text += "\n" + t("Settings locked during detox", "Réglages verrouillés pendant la détox");
    toggle.setSummary(text);
    for (String[] r : s.rows("SELECT name,last,id FROM peers")) {
      long last = Long.parseLong(r[1]);
      peer.setTitle(r[0] + " · " + r[2].substring(4, 10));
      String info =
          (last == 0
              ? t("Waiting for peer", "En attente de l’autre appareil")
              : t("Last contact ", "Dernier contact le ")
                  + DateFormat.getDateTimeInstance().format(new Date(last)));
      for (String[] sent : s.rows("SELECT state,until FROM sent ORDER BY rowid DESC LIMIT 1")) {
        String st = sent[0];
        if (Long.parseLong(sent[1]) <= System.currentTimeMillis()
            && !st.matches("active|busy|pong")) st = "expired";
        info += "\n" + Ui.status(this, st);
      }
      peer.setSummary(info);
    }
  }

  private void change(boolean enabled) {
    s.set("enabled", enabled ? "1" : "0");
    if (enabled) {
      s.set("since", String.valueOf(System.currentTimeMillis()));
      Stream.ensure(this);
      ping();
    } else {
      stopService(new Intent(this, Stream.class));
      Delivery.cancel(this);
      s.db.delete("tx", null, null);
      s.db.delete("inbox", "state IN ('received','tap')", null);
    }
  }

  private void ping() {
    try {
      Delivery.request(this, s.get("peer"), "ping", System.currentTimeMillis() + 600000);
    } catch (Exception e) {
      toast(t("Pairing key unavailable", "Clé d’association indisponible"));
    }
  }

  private void choose() {
    new MaterialAlertDialogBuilder(this)
        .setTitle(t("Pair a device", "Associer un appareil"))
        .setItems(
            new String[] {t("Create code", "Créer un code"), t("Enter code", "Saisir un code")},
            (d, i) -> {
              if (locked()) return;
              if (i == 0) {
                try {
                  String code = Wire.code();
                  attach(code, true);
                  if (!s.get("self").isEmpty()) showCode(code);
                } catch (Exception e) {
                  toast(t("Pairing failed", "Échec de l’association"));
                }
              } else {
                EditText input = new EditText(this);
                input.setInputType(
                    InputType.TYPE_CLASS_TEXT
                        | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                        | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
                input.setFilters(
                    new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(80)});
                input.setSaveEnabled(false);
                input.setImportantForAutofill(android.view.View.IMPORTANT_FOR_AUTOFILL_NO);
                AlertDialog dialog =
                    new MaterialAlertDialogBuilder(this)
                        .setTitle(t("Private code", "Code privé"))
                        .setView(input)
                        .setPositiveButton(
                            android.R.string.ok,
                            (a, b) -> attach(input.getText().toString(), false))
                        .setNegativeButton(android.R.string.cancel, null)
                        .create();
                dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
                dialog.show();
              }
            })
        .show();
  }

  private void showCode(String code) {
    AlertDialog dialog =
        new MaterialAlertDialogBuilder(this)
            .setTitle(t("Private code", "Code privé"))
            .setMessage(
                code
                    + "\n\n"
                    + t(
                        "Enter it on the other device now. Anyone with this code can start a"
                            + " session. Unpair to generate a new one.",
                        "Saisis ce code sur ton autre appareil. Toute personne qui le possède peut"
                            + " lancer une session. Pour en créer un nouveau, dissocie"
                            + " l’appareil."))
            .setPositiveButton(android.R.string.ok, null)
            .create();
    dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
    dialog.show();
  }

  private void attach(String code, boolean first) {
    if (locked()) return;
    try {
      Identity.pair(s, code, first);
      Stream.ensure(this);
      ping();
    } catch (Exception e) {
      toast(t("Check the code or Keystore", "Vérifie le code ou le stockage sécurisé"));
    }
    refresh();
  }

  @Override
  protected void onResume() {
    super.onResume();
    if (s != null && toggle != null) {
      Stream.ensure(this);
      tick.run();
    }
  }

  @Override
  protected void onPause() {
    timer.removeCallbacks(tick);
    super.onPause();
  }

  @Override
  public boolean onSupportNavigateUp() {
    finish();
    return true;
  }
}
