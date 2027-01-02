package fr.nesquik.detox;

import android.content.Context;
import android.content.DialogInterface;
import android.os.Build;
import android.view.View;
import android.widget.*;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.radiobutton.MaterialRadioButton;

/** Scoped to the native synchronous callback. Nothing is set when the dialog is cancelled. */
public final class Scope {
  private static final ThreadLocal<Boolean> LOCAL = new ThreadLocal<>();

  static boolean localOnly() {
    return Boolean.TRUE.equals(LOCAL.get());
  }

  static String label(Context c, boolean local) {
    return local
        ? Ui.t(c, "This device only", "Cet appareil uniquement")
        : Ui.t(c, "Both devices", "Les deux appareils");
  }

  static void invoke(
      boolean local,
      DialogInterface.OnClickListener nativeClick,
      DialogInterface dialog,
      int which) {
    Boolean previous = LOCAL.get();
    LOCAL.set(local);
    try {
      nativeClick.onClick(dialog, which);
    } finally {
      if (previous == null) LOCAL.remove();
      else LOCAL.set(previous);
    }
  }

  public static DialogInterface.OnClickListener decorate(
      MaterialAlertDialogBuilder builder, DialogInterface.OnClickListener original) {
    if (Build.VERSION.SDK_INT < 26 || original == null) return original;
    try {
      Context c = builder.getContext();
      Store s = Store.get(c);
      if (!s.enabled() || s.get("peer").isEmpty()) return original;
      RadioGroup group = new RadioGroup(c);
      group.setOrientation(LinearLayout.VERTICAL);
      float density = c.getResources().getDisplayMetrics().density;
      int pad = Math.round(20 * density);
      group.setPaddingRelative(pad, 0, pad, 0);
      RadioButton local = null;
      boolean defaultLocal = "1".equals(s.get("manualLocal"));
      for (int i = 0; i < 2; i++) {
        RadioButton button = new MaterialRadioButton(c);
        button.setId(View.generateViewId());
        button.setText(label(c, i == 1));
        button.setMinHeight(Math.round(48 * density));
        button.setPaddingRelative(Math.round(8 * density), 0, 0, 0);
        group.addView(
            button, LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        if (i == 1) local = button;
        if ((i == 1) == defaultLocal) group.check(button.getId());
      }
      final RadioButton selection = local;
      builder.setView(group);
      return (dialog, which) -> invoke(selection.isChecked(), original, dialog, which);
    } catch (RuntimeException | LinkageError unavailable) {
      // If the selector cannot render, allow the original local challenge only.
      return (dialog, which) -> invoke(true, original, dialog, which);
    }
  }
}
