package fr.nesquik.visual;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import app.morphe.extension.shared.theme.ThemeUtils;
import java.util.function.BooleanSupplier;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/** Shared by the editor, new range, library and restore dialogs. */
final class Panel {
    final Context c;
    final LinearLayout box;
    final int ink;
    final Dialog dialog;
    final Activity host;
    private final LinearLayout panel;
    private final int secondary, field, muted;
    private final boolean dark;

    Panel(Activity a, String title) {
        host=a;
        // YouTube can be dark while Android is light (and vice versa).
        int surface = ThemeUtils.getDialogBackgroundColor();
        dark = Color.luminance(surface) < 0.18f;
        ink = dark ? Color.WHITE : Color.BLACK;
        secondary = mix(surface, ink, 0.095f);
        field = mix(surface, ink, 0.05f);
        muted = mix(surface, ink, 0.75f);
        dialog = new Dialog(a, dark ? android.R.style.Theme_Material_Dialog_Alert
                : android.R.style.Theme_Material_Light_Dialog_Alert);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCanceledOnTouchOutside(true);
        c = dialog.getContext();
        panel = new LinearLayout(c);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(24), dp(18), dp(24), dp(22));
        panel.setBackground(round(surface, 28));

        ScrollView scroll = new ScrollView(c);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setVerticalScrollBarEnabled(false);
        box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(box);
        panel.addView(scroll, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, 1));
        TextView heading = new TextView(c);
        heading.setText(title);
        heading.setTextSize(18);
        heading.setTextColor(ink);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        heading.setGravity(Gravity.CENTER);
        heading.setAccessibilityHeading(true);
        heading.setPadding(0, 0, 0, dp(6));
        box.addView(heading);
    }

    int dp(int n) { return Math.round(n * c.getResources().getDisplayMetrics().density); }

    private static int mix(int from, int to, float weight) {
        return Color.rgb(Math.round(Color.red(from)*(1-weight) + Color.red(to)*weight),
                Math.round(Color.green(from)*(1-weight) + Color.green(to)*weight),
                Math.round(Color.blue(from)*(1-weight) + Color.blue(to)*weight));
    }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        return shape;
    }

    TextView label(String text) {
        TextView v = new TextView(c);
        v.setText(text);
        v.setTextColor(muted);
        v.setTextSize(14);
        v.setPadding(0, dp(5), 0, dp(5));
        box.addView(v);
        return v;
    }

    void section(String text) {
        TextView heading = label(text);
        heading.setTextColor(ink);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        heading.setPadding(0, dp(12), 0, dp(2));
        heading.setAccessibilityHeading(true);
    }

    EditText area(String initial, String hint) {
        EditText t = new EditText(c);
        t.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE |
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        t.setGravity(Gravity.TOP | Gravity.START);
        t.setMinLines(3);
        t.setTypeface(Typeface.MONOSPACE);
        t.setTextSize(15);
        t.setTextColor(ink);
        t.setHintTextColor(muted);
        t.setBackground(round(field, 12));
        t.setPadding(dp(12), dp(10), dp(12), dp(10));
        t.setHint(hint);
        t.setText(initial);
        add(box, t, 6);
        return t;
    }

    private void add(LinearLayout parent, View view, int gap) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        params.topMargin = dp(gap);
        parent.addView(view, params);
    }

    Button pill(String label, boolean primary, Runnable action) {
        Button b = new Button(c, null, 0);
        b.setText(label);
        b.setTextSize(14);
        b.setTextColor(primary ? (dark ? Color.BLACK : Color.WHITE) : ink);
        b.setAllCaps(false);
        b.setGravity(Gravity.CENTER);
        b.setMinWidth(0);
        b.setMinHeight(dp(44));
        b.setPadding(dp(8), dp(8), dp(8), dp(8));
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(
                (primary == dark) ? 0x22000000 : 0x33FFFFFF),
                round(primary ? ink : secondary, 48), null));
        b.setOnClickListener(v -> action.run());
        return b;
    }

    void button(String label, Runnable action) {
        add(box, pill(label, false, action), 8);
    }

    void pair(String first, Runnable left, String second, Runnable right) {
        row(box, pill(first, false, left), pill(second, false, right), 1f, 8);
    }

    void row(LinearLayout parent, Button left, Button right, float weight, int gap) {
        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(left, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, WRAP_CONTENT, weight);
        params.setMarginStart(dp(8));
        row.addView(right, params);
        add(parent, row, gap);
    }

    Dialog show(String title, BooleanSupplier accept) {
        Button cancel = pill(c.getString(android.R.string.cancel), false, dialog::dismiss);
        Button confirm = pill(title, true, () -> {
            if (accept.getAsBoolean()) dialog.dismiss();
        });
        cancel.setId(android.R.id.button2);
        confirm.setId(android.R.id.button1);
        row(panel, cancel, confirm, 1.35f, 16);
        dialog.setContentView(panel);
        Window window = dialog.getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        int width = Math.round(c.getResources().getDisplayMetrics().widthPixels * 0.9f);
        window.setLayout(Math.min(width, dp(480)), WRAP_CONTENT);
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
        dialog.show();
        return dialog;
    }
}
