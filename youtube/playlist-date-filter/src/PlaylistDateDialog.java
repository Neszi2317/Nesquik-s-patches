package fr.nesquik.playlistdate;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.InputType;
import android.text.TextUtils;
import android.util.Log;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.TextView;
import app.morphe.extension.shared.Utils;
import app.morphe.extension.shared.theme.ThemeUtils;
import app.morphe.extension.shared.ui.CustomDialog;
import app.morphe.extension.youtube.patches.utils.SearchDialog;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;

public final class PlaylistDateDialog {
    private static final int MAX_REMEMBERED_PLAYLISTS = 10;
    // Only accessed on the UI thread, and the values do not retain the activity.
    private static final Map<Activity, Map<String, Filter>> remembered = new WeakHashMap<>();

    private static final class Filter {
        final DateRange dates;
        final boolean byAddition;

        Filter(DateRange dates, boolean byAddition) {
            this.dates = dates;
            this.byAddition = byAddition;
        }
    }

    private PlaylistDateDialog() {}

    /** Morphe subtracts one from the anchor order to place its search button. */
    public static int getSearchAnchorOrder(MenuItem item) {
        return item == null ? Menu.NONE + 1 : Math.max(1, item.getOrder());
    }

    /** Keeps Morphe's playlist search available in compact action bars. */
    public static void keepSearchInActionBar(MenuItem item) {
        item.setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
    }

    /** Replaces the one SearchDialog.show call in Morphe's Playlist search patch. */
    public static void show(Activity activity, String title, Consumer<String> originalSearch, String playlistId) {
        try {
            showWithDates(activity, title, originalSearch, playlistId);
        } catch (RuntimeException | LinkageError ex) {
            Log.e("PlaylistDateFilter", "Unable to add the playlist date controls", ex);
            SearchDialog.show(activity, title, originalSearch);
        }
    }

    private static void showWithDates(Activity activity, String title,
                                      Consumer<String> originalSearch, String playlistId) {
        Locale locale = activity.getResources().getConfiguration().getLocales().get(0);
        Map<String, Filter> filters = remembered.computeIfAbsent(activity, ignored ->
                new LinkedHashMap<>(MAX_REMEMBERED_PLAYLISTS, 0.75f, true) {
                    @Override
                    protected boolean removeEldestEntry(Map.Entry<String, Filter> eldest) {
                        return size() > MAX_REMEMBERED_PLAYLISTS;
                    }
                });
        var dialog = new Dialog(activity, dialogTheme());
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCanceledOnTouchOutside(true);
        Context theme = dialog.getContext();
        int inset = dp(theme, 24);
        var panel = new LinearLayout(theme);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(inset, dp(theme, 16), inset, inset);
        panel.setBackground(CustomDialog.createRoundedBackground(28, ThemeUtils.getDialogBackgroundColor()));

        var heading = label(theme, title);
        heading.setTextSize(18);
        heading.setTextColor(ThemeUtils.getDialogTitleColor());
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        heading.setGravity(Gravity.CENTER);
        heading.setAccessibilityHeading(true);
        var titleParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleParams.bottomMargin = dp(theme, 16);
        panel.addView(heading, titleParams);

        var content = new LinearLayout(theme);
        content.setOrientation(LinearLayout.VERTICAL);
        var edit = CustomDialog.createEditText(theme);
        edit.setHint(title);
        edit.setHintTextColor(edit.getTextColors().withAlpha(179));
        edit.setSingleLine(true);
        edit.setInputType(InputType.TYPE_CLASS_TEXT);
        edit.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        content.addView(edit, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        var controls = new DateControls(activity, theme, locale,
                filters.getOrDefault(playlistId, new Filter(DateRange.EMPTY, false)),
                WatchLaterDates.PLAYLIST.equals(playlistId));
        content.addView(controls.layout, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        var scroll = new ScrollView(theme);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.addView(content);
        panel.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        var cancel = secondaryButton(theme, theme.getString(android.R.string.cancel), dialog::dismiss);
        controls.search = dialogButton(theme, phrase(locale, "Rechercher", "Search"), true, () -> {
            DateRange range = controls.dates;
            if (!range.isValid()) return;
            String query = edit.getText().toString().trim();
            filters.put(playlistId, new Filter(range, controls.byAddition));
            dialog.dismiss();
            if (range.isEmpty()) {
                if (!query.isEmpty()) originalSearch.accept(query);
            } else {
                PlaylistDateResults.show(activity, locale, playlistId, query, range, controls.byAddition);
            }
        });
        edit.setOnEditorActionListener((view, action, event) -> {
            if (action != android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) return false;
            if (controls.search.isEnabled()) controls.search.performClick();
            return true;
        });
        var actions = buttonRow(theme, cancel, controls.search);
        var searchParams = (LinearLayout.LayoutParams) controls.search.getLayoutParams();
        searchParams.weight = 1.35f;
        panel.addView(actions);
        controls.refresh();

        dialog.setContentView(panel);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setGravity(Gravity.CENTER);
            int width = Math.round(theme.getResources().getDisplayMetrics().widthPixels * 0.90f);
            window.setLayout(Math.min(width, dp(theme, 480)), ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setWindowAnimations(android.R.style.Animation_Dialog);
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE |
                    WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        edit.requestFocus();
        dialog.show();
    }

    private static int dialogTheme() {
        return Utils.isDarkModeEnabled() ? android.R.style.Theme_Material_Dialog_Alert
                : android.R.style.Theme_Material_Light_Dialog_Alert;
    }

    private static final class DateControls {
        final Activity activity;
        final Context theme;
        final Locale locale;
        final DateTimeFormatter format;
        final LinearLayout layout;
        final Button from;
        final Button until;
        final Button clear;
        final TextView error;
        final Button dateType;
        final Button importDates;
        DateRange dates;
        boolean byAddition;
        Button search;

        DateControls(Activity activity, Context theme, Locale locale, Filter initial, boolean watchLater) {
            this.activity = activity;
            this.theme = theme;
            this.locale = locale;
            this.dates = initial.dates;
            this.byAddition = watchLater && initial.byAddition;
            format = DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(locale);
            layout = new LinearLayout(theme);
            layout.setOrientation(LinearLayout.VERTICAL);
            layout.setPadding(0, dp(theme, 12), 0, 0);

            TextView heading = label(theme, phrase(locale, "Filtrer par période", "Filter by date"));
            heading.setTypeface(Typeface.DEFAULT_BOLD);
            layout.addView(heading);

            if (watchLater) {
                dateType = textButton(theme, locale);
                dateType.setOnClickListener(view -> pickDateType());
                layout.addView(dateType);
                importDates = textButton(theme, locale);
                importDates.setText(phrase(locale, "Importer le CSV Takeout", "Import Takeout CSV"));
                importDates.setOnClickListener(view -> TakeoutPicker.open(activity));
                layout.addView(importDates);
            } else {
                dateType = null;
                importDates = null;
            }

            from = pickButton(true);
            until = pickButton(false);
            layout.addView(buttonRow(theme, from, until));

            clear = textButton(theme, locale);
            clear.setText(phrase(locale, "Effacer les dates", "Clear dates"));
            clear.setOnClickListener(view -> {
                dates = DateRange.EMPTY;
                refresh();
            });
            layout.addView(clear, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            error = label(theme, phrase(locale,
                    "La date de début doit précéder ou égaler la date de fin.",
                    "The start date must be on or before the end date."));
            error.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            layout.addView(error);
        }

        private void pickDateType() {
            var menu = new PopupMenu(theme, dateType);
            menu.getMenu().add(1, 1, 0, phrase(locale, "Date de publication", "Publication date"))
                    .setChecked(!byAddition);
            menu.getMenu().add(1, 2, 1, phrase(locale, "Date d’ajout", "Date added"))
                    .setChecked(byAddition);
            menu.getMenu().setGroupCheckable(1, true, true);
            menu.setOnMenuItemClickListener(item -> {
                byAddition = item.getItemId() == 2;
                refresh();
                return true;
            });
            menu.show();
        }

        private static Button textButton(Context context, Locale locale) {
            var button = new Button(context, null, android.R.attr.borderlessButtonStyle);
            button.setAllCaps(false);
            button.setTextSize(14);
            button.setTextLocale(locale);
            button.setMinHeight(dp(context, 48));
            button.setTextColor(ThemeUtils.getDialogTextColor());
            return button;
        }

        private Button pickButton(boolean start) {
            return secondaryButton(theme, "", () -> pick(start));
        }

        private void pick(boolean start) {
            LocalDate picked = start ? dates.start() : dates.end();
            LocalDate other = start ? dates.end() : dates.start();
            LocalDate initial = picked != null ? picked : other != null ? other : LocalDate.now();
            var input = activity.getSystemService(InputMethodManager.class);
            if (input != null) input.hideSoftInputFromWindow(from.getWindowToken(), 0);
            var picker = new DatePickerDialog(activity, dialogTheme(), (view, year, month, day) -> {
                LocalDate date = LocalDate.of(year, month + 1, day);
                dates = start ? new DateRange(date, dates.end()) : new DateRange(dates.start(), date);
                refresh();
            }, initial.getYear(), initial.getMonthValue() - 1, initial.getDayOfMonth());
            picker.setTitle(start ? phrase(locale, "Date de début", "Start date")
                    : phrase(locale, "Date de fin", "End date"));
            picker.show();
        }

        void refresh() {
            if (dateType != null) {
                dateType.setText(byAddition ? phrase(locale, "Date d’ajout ▾", "Date added ▾")
                        : phrase(locale, "Date de publication ▾", "Publication date ▾"));
                importDates.setVisibility(byAddition ? View.VISIBLE : View.GONE);
            }
            setDate(from, dates.start(), phrase(locale, "Du", "From"),
                    phrase(locale, "Date de début", "Start date"));
            setDate(until, dates.end(), phrase(locale, "Au", "To"),
                    phrase(locale, "Date de fin", "End date"));
            clear.setVisibility(dates.isEmpty() ? View.GONE : View.VISIBLE);
            error.setVisibility(dates.isValid() ? View.GONE : View.VISIBLE);
            search.setEnabled(dates.isValid());
            search.setAlpha(dates.isValid() ? 1f : 0.5f);
        }

        private void setDate(Button button, LocalDate date, String prefix, String label) {
            button.setText(date == null ? label : prefix + " " + format.format(date));
            button.setContentDescription(date == null ? label : label + ", " + format.format(date));
        }
    }

    // Morphe changed createButtonRow from two buttons to varargs in 2.6.
    // Keep an identical layout across both runtime signatures.
    static LinearLayout buttonRow(Context context, Button first, Button second) {
        var row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        int height = dp(context, 44);
        row.addView(first, new LinearLayout.LayoutParams(0, height, 1f));
        var end = new LinearLayout.LayoutParams(0, height, 1f);
        end.setMarginStart(dp(context, 8));
        row.addView(second, end);
        return row;
    }

    static Button secondaryButton(Context context, String text, Runnable onClick) {
        return dialogButton(context, text, false, onClick);
    }

    private static Button dialogButton(Context context, String text, boolean primary, Runnable onClick) {
        var button = new Button(context, null, 0);
        button.setText(text);
        button.setTextSize(14);
        button.setAllCaps(false);
        button.setSingleLine(true);
        button.setEllipsize(TextUtils.TruncateAt.END);
        button.setGravity(Gravity.CENTER);
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        int padding = dp(context, 8);
        button.setPadding(padding, 0, padding, 0);
        int foreground = primary ? ThemeUtils.getOkButtonTextColor()
                : ThemeUtils.getCancelOrNeutralButtonTextColor();
        int background = primary ? ThemeUtils.getOkButtonBackgroundColor()
                : ThemeUtils.getCancelOrNeutralButtonBackgroundColor();
        button.setTextColor(foreground);
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(foreground).withAlpha(31),
                CustomDialog.createRoundedBackground(20, background), null));
        button.setOnClickListener(view -> onClick.run());
        return button;
    }

    static TextView label(Context context, String text) {
        var label = new TextView(context);
        label.setText(text);
        label.setTextSize(14);
        label.setTextColor(ThemeUtils.getDialogTextColor());
        return label;
    }

    static int dp(Context context, int dp) {
        return Math.round(dp * context.getResources().getDisplayMetrics().density);
    }

    static String phrase(Locale locale, String french, String english) {
        return "fr".equals(locale.getLanguage()) ? french : english;
    }
}
