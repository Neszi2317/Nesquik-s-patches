package fr.nesquik.visual;

import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.preference.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.util.Map;
import app.morphe.extension.shared.Utils;
import app.morphe.extension.youtube.patches.VideoInformation;
import app.morphe.extension.youtube.patches.utils.FlyoutUtils;
import app.morphe.extension.youtube.patches.components.PlayerFlyoutMenuComponentsFilter;

@SuppressWarnings("deprecation")
public final class Editor {
    private static volatile String cardId;
    // An undecodable card is distinct from a menu opened directly by the player.
    public static void newCard(Object payload) { cardId = payload == null ? null : ""; }
    public static void card(String id) { cardId = id; }

    private static String text(Context c,String fr,String en) {
        return "fr".equals(c.getResources().getConfiguration().getLocales().get(0).getLanguage()) ? fr : en;
    }

    public static int menu(Object panel,int index) {
        String source = cardId;
        cardId = null;
        String raw = FlyoutUtils.getFlyoutVideoId();
        final String id;
        if (Segments.valid(source) && source.equals(raw)) id = source;
        else if (source == null && (raw == null || raw.isEmpty())
                && PlayerFlyoutMenuComponentsFilter.getTopFlyoutMenuVisible())
            id = VideoInformation.getLoadedVideoId();
        else return index;
        Activity host = Utils.getActivity();
        if (!Segments.valid(id) || host == null) return index;
        return FlyoutUtils.addFlyoutButton(panel,new Eye(host),
            text(host,"Masquer des passages","Hide visual segments"),v -> {
                FlyoutUtils.dismissFlyout();
                Activity a = Utils.getActivity();
                if (a != null && !a.isFinishing() && !a.isDestroyed()) edit(a,id);
            },index);
    }

    public static void settings(PreferenceFragment fragment) {
        PreferenceScreen root = fragment.getPreferenceScreen();
        Activity a = fragment.getActivity();
        if (a == null || root == null || root.findPreference("nesquik_visual") != null) return;
        Preference preference = new Preference(a);
        preference.setKey("nesquik_visual");
        preference.setPersistent(false);
        preference.setTitle("Visual Segment Blocker");
        preference.setSummary(text(a,"Passages masqués, marge et sauvegarde locale","Hidden segments, margin and local backup"));
        preference.setOnPreferenceClickListener(p -> { manage(a); return true; });
        root.addPreference(preference);
    }

    private static int dp(Context c,int n) {
        return Math.round(c.getResources().getDisplayMetrics().density*n);
    }

    private static final class Eye extends Drawable {
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        final int size;
        Eye(Context c) {
            size = dp(c,24);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.8f);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setColor(Color.BLACK);
        }
        public int getIntrinsicWidth() { return size; }
        public int getIntrinsicHeight() { return size; }
        public void draw(Canvas c) {
            Rect r = getBounds();
            c.save();
            c.translate(r.left,r.top);
            c.scale(r.width()/24f,r.height()/24f);
            Path p = new Path();
            p.moveTo(9,5.6f); p.quadTo(16,3,22,12); p.quadTo(21,14,19,15.8f);
            p.moveTo(15,18.3f); p.quadTo(8,21,2,12); p.quadTo(3,10,5.5f,7.8f);
            p.moveTo(3,3); p.lineTo(21,21);
            c.drawPath(p,paint);
            c.drawCircle(12,12,3,paint);
            c.restore();
        }
        public void setAlpha(int a) { paint.setAlpha(a); invalidateSelf(); }
        public void setColorFilter(ColorFilter f) { paint.setColorFilter(f); invalidateSelf(); }
        public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    private static class Panel {
        final AlertDialog.Builder builder;
        final Context c;
        final LinearLayout box;
        Panel(Activity a,String title) {
            boolean dark = (a.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
            builder = new AlertDialog.Builder(a,dark ? android.R.style.Theme_Material_Dialog_Alert
                    : android.R.style.Theme_Material_Light_Dialog_Alert).setTitle(title)
                    .setNegativeButton(android.R.string.cancel,null);
            c = builder.getContext();
            ScrollView scroll = new ScrollView(c);
            box = new LinearLayout(c);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(dp(c,22),dp(c,10),dp(c,22),dp(c,6));
            scroll.addView(box);
            builder.setView(scroll);
        }
        void label(String title) {
            TextView t = new TextView(c);
            t.setText(title); t.setTextSize(14); t.setPadding(0,dp(c,6),0,dp(c,6)); box.addView(t);
        }
        EditText area(String initial,String hint) {
            EditText t = new EditText(c);
            t.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE|
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            t.setGravity(Gravity.TOP|Gravity.START);
            t.setMinLines(3); t.setTypeface(Typeface.MONOSPACE); t.setTextSize(15);
            t.setHint(hint); t.setText(initial); box.addView(t);
            return t;
        }
        void button(String label,Runnable action) {
            Button b = new Button(c,null,android.R.attr.borderlessButtonStyle);
            b.setAllCaps(false); b.setText(label); b.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
            b.setOnClickListener(v -> action.run()); box.addView(b);
        }
        AlertDialog show(String title,java.util.function.Predicate<AlertDialog> accept) {
            AlertDialog d = builder.setPositiveButton(title,null).show();
            d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                if (accept.test(d)) d.dismiss();
            });
            return d;
        }
    }

    private static void message(Context c,String fr,String en) {
        Toast.makeText(c,text(c,fr,en),Toast.LENGTH_SHORT).show();
    }

    private static void copy(Context c,String value) {
        try {
            c.getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Visual Segment Blocker",value));
            message(c,"Copié","Copied");
        } catch (RuntimeException ex) { message(c,"Copie impossible","Copy failed"); }
    }

    private static void stamp(Activity a,String id,EditText field,boolean start) {
        if (!id.equals(VideoInformation.getLoadedVideoId())) {
            message(a,"La vidéo a changé","Video changed"); return;
        }
        long position = VideoInformation.localPlaybackTime();
        if (position < 0) { message(a,"Position indisponible","Position unavailable"); return; }
        String before = field.getText().toString().trim();
        if (!start && !before.endsWith("-")) {
            message(a,"Ajoute d’abord un début","Set a start first"); return;
        }
        field.setText(before + (start ? (before.isEmpty() ? "" : "\n") : " ")
                + Segments.clock(position) + (start ? " - " : ""));
        field.setSelection(field.length());
    }

    static void edit(Activity a,String id) {
        Segments old = Blocker.data(a).videos.getOrDefault(id,Segments.EMPTY);
        Panel p = new Panel(a,text(a,"Masquer des passages","Hide visual segments"));
        p.label(id + "   ·   " + old.size() + text(a," passage(s)"," segment(s)"));
        p.label(text(a,"Colle ou modifie une plage par ligne. Efface une ligne pour la supprimer.",
                "Paste or edit one range per line. Delete a line to remove it."));
        EditText field = p.area(old.toString(),"00:15 - 00:28\n01:32 - 01:45");
        p.button(text(a,"Ajouter un intervalle","Add a range"),() -> {
            Panel row = new Panel(a,text(a,"Nouvel intervalle","New range"));
            row.label(text(a,"Début et fin","Start and end"));
            EditText range = row.area("","01:30 - 01:45");
            range.setMinLines(1);
            row.show(text(a,"Ajouter","Add"),d -> {
                try {
                    Segments parsed = Segments.parse(range.getText().toString());
                    if (parsed.size()==0) throw new IllegalArgumentException();
                    String before = field.getText().toString().trim();
                    field.setText(before + (before.isEmpty() ? "" : "\n") + parsed);
                    field.setSelection(field.length());
                    return true;
                } catch (IllegalArgumentException ex) {
                    range.setError(text(a,"Intervalle invalide","Invalid range"));
                    return false;
                }
            });
        });
        if (id.equals(VideoInformation.getLoadedVideoId())) {
            p.button(text(a,"Début à la position actuelle","Start at current time"),() -> stamp(a,id,field,true));
            p.button(text(a,"Fin à la position actuelle","End at current time"),() -> stamp(a,id,field,false));
        }
        p.button(text(a,"Copier les passages","Copy segments"),() -> copy(a,field.getText().toString()));
        p.show(text(a,"Enregistrer","Save"),dialog -> {
            try {
                Segments value = Segments.parse(field.getText().toString());
                Segments.Library next = Segments.Library.decode(Blocker.data(a).encode());
                if (value.size()==0) next.videos.remove(id); else next.videos.put(id,value);
                Blocker.save(a,next);
                message(a,value.size()+" passage(s) enregistré(s)",value.size()+" segment(s) saved");
                return true;
            } catch (IllegalArgumentException ex) {
                field.setError("MAX".equals(ex.getMessage()) ? text(a,"Liste trop longue","List too long")
                    : text(a,"Plage invalide, ligne ","Invalid range on line ")+ex.getMessage());
            } catch (Exception ex) { field.setError(text(a,"Sauvegarde impossible","Unable to save")); }
            return false;
        });
    }

    static void manage(Activity a) {
        Segments.Library current = Blocker.data(a);
        Panel p = new Panel(a,"Visual Segment Blocker");
        Switch enabled = new Switch(p.c);
        enabled.setText(text(a,"Masquage actif","Masking enabled"));
        enabled.setChecked(current.enabled);
        p.box.addView(enabled);
        p.label(text(a,"Marge avant et après en ms (0 à 10 000)","Margin on each side in ms (0 to 10,000)"));
        EditText margin = new EditText(p.c);
        margin.setInputType(InputType.TYPE_CLASS_NUMBER);
        margin.setText(String.valueOf(current.margin)); p.box.addView(margin);
        p.label(text(a,"Quand la liste est active, le patch tente de bloquer tous les aperçus automatiques du flux et ceux de la barre des vidéos enregistrées.",
            "When active, the patch tries to block autoplay across the feed and seek previews on saved videos."));
        AlertDialog[] holder = new AlertDialog[1];
        p.button(text(a,"Exporter le JSON dans le presse-papiers","Copy JSON backup"),() -> {
            try { copy(a,current.encode()); } catch (Exception ex) { message(a,"Erreur JSON","JSON error"); }
        });
        p.button(text(a,"Restaurer une sauvegarde JSON","Restore JSON backup"),() -> {
            holder[0].dismiss();
            Panel restore = new Panel(a,text(a,"Restaurer la sauvegarde","Restore backup"));
            restore.label(text(a,"Cette action remplacera toutes les vidéos et les réglages.",
                    "This replaces all saved videos and settings."));
            EditText field = restore.area("","JSON");
            restore.show(text(a,"Remplacer","Replace"),d -> {
                try {
                    Blocker.save(a,Segments.Library.decode(field.getText().toString()));
                    manage(a);
                    return true;
                } catch (Exception ex) { field.setError(text(a,"Sauvegarde invalide","Invalid backup")); return false; }
            });
        });
        String playing = VideoInformation.getLoadedVideoId();
        if (Segments.valid(playing)) p.button(text(a,"Vidéo en cours","Current video")+"   ·   "+playing,
                () -> { holder[0].dismiss(); edit(a,playing); });
        p.label(text(a,"Vidéos enregistrées","Saved videos")+"  ·  "+current.videos.size());
        for (Map.Entry<String,Segments> entry : current.videos.entrySet()) {
            String id = entry.getKey();
            p.button(id+"   ·   "+entry.getValue().size(),() -> { holder[0].dismiss(); edit(a,id); });
        }
        holder[0] = p.show(text(a,"Appliquer","Apply"),d -> {
            try {
                int ms = Integer.parseInt(margin.getText().toString());
                if (ms<0 || ms>10000) throw new IllegalArgumentException();
                Segments.Library next = Segments.Library.decode(current.encode());
                next.enabled = enabled.isChecked();
                next.margin = ms;
                Blocker.save(a,next);
                return true;
            } catch (Exception ex) { margin.setError("0 – 10000"); return false; }
        });
    }
}
