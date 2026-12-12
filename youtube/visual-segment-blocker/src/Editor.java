package fr.nesquik.visual;

import android.app.*;
import android.content.*;
import app.morphe.extension.shared.theme.ThemeUtils;
import android.graphics.*;
import android.graphics.drawable.BitmapDrawable;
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
        return FlyoutUtils.addFlyoutButton(panel,eye(host),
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
        // Morphe can omit empty sections on minimal builds.
        for (String key : new String[]{"morphe_video_screen", "morphe_settings_screen_12_video",
                "morphe_player_screen_sort_by_title", "morphe_player_screen",
                "morphe_settings_screen_06_player"}) {
            Preference screen = root.findPreference(key);
            if (screen instanceof PreferenceGroup && ((PreferenceGroup) screen).addPreference(preference)) return;
        }
        root.addPreference(preference);
    }

    private static int dp(Context c,int n) {
        return Math.round(c.getResources().getDisplayMetrics().density*n);
    }

    // FlyoutUtils applies ImageView.setImageTintList after inflation. BitmapDrawable
    // implements tint support, whereas the old custom Drawable ignored setTintList.
    private static BitmapDrawable eye(Context context) {
        int size = dp(context, 24);
        Bitmap bitmap = Bitmap.createBitmap(context.getResources().getDisplayMetrics(),
                size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.scale(size / 24f, size / 24f);
        Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(1.8f);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setColor(ThemeUtils.getAppForegroundColor());
        Path outline = new Path();
        outline.moveTo(9.5f, 5.7f);
        outline.cubicTo(14.5f, 4.4f, 19.5f, 7, 22, 12);
        outline.quadTo(21, 14, 19.1f, 15.6f);
        outline.moveTo(16.6f, 17.4f);
        outline.cubicTo(11, 20.5f, 5, 17.8f, 2, 12);
        outline.quadTo(3.5f, 9.1f, 6.1f, 7.2f);
        outline.moveTo(3, 3);
        outline.lineTo(21, 21);
        canvas.drawPath(outline, stroke);
        canvas.drawArc(8.7f, 8.7f, 15.3f, 15.3f, 45, 180, false, stroke);
        canvas.drawArc(8.7f, 8.7f, 15.3f, 15.3f, 265, 100, false, stroke);
        return new BitmapDrawable(context.getResources(), bitmap);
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
        String unit = old.size() > 1 ? text(a," passages"," segments")
                : text(a," passage",old.size()==1 ? " segment" : " segments");
        p.label(id + "   ·   " + old.size() + unit).setGravity(Gravity.CENTER);
        p.section(text(a,"Un intervalle par ligne","One range per line"));
        EditText field = p.area(old.toString(),"00:15 - 00:28\n01:32 - 01:45");
        field.setContentDescription(text(a,"Passages à masquer","Segments to hide"));
        p.pair(text(a,"Ajouter","Add range"),() -> {
            Panel row = new Panel(a,text(a,"Nouvel intervalle","New range"));
            row.label(text(a,"Début et fin","Start and end"));
            EditText range = row.area("","01:30 - 01:45");
            range.setMinLines(1);
            row.show(text(a,"Ajouter","Add"),() -> {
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
        },text(a,"Copier","Copy"),() -> copy(a,field.getText().toString()));
        if (id.equals(VideoInformation.getLoadedVideoId())) {
            p.section(text(a,"Position actuelle","Current position"));
            p.pair(text(a,"Début","Start"),() -> stamp(a,id,field,true),
                    text(a,"Fin","End"),() -> stamp(a,id,field,false));
        }
        boolean wasReviewed=Link.reviewed(a,id);
        Switch checked = new Switch(p.c);
        checked.setText(text(a,"Liste vide = vidéo analysée","Empty list = reviewed"));
        checked.setTextColor(p.ink);
        checked.setChecked(wasReviewed);
        p.box.addView(checked);
        p.show(text(a,"Enregistrer","Save"),() -> {
            try {
                if(!old.toString().equals(Blocker.data(a).videos.getOrDefault(id,Segments.EMPTY).toString())
                        || wasReviewed!=Link.reviewed(a,id)){
                    field.setError(text(a,"Liste modifiée, rouvre la vidéo","List changed, reopen the video"));
                    return false;
                }
                Segments value = Segments.parse(field.getText().toString());
                Segments.Library next = Segments.Library.decode(Blocker.data(a).encode());
                if (value.size()==0) next.videos.remove(id); else next.videos.put(id,value);
                Blocker.write(a,next);
                Link.review(a,id,value.size()==0 && checked.isChecked());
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
        enabled.setTextColor(p.ink);
        enabled.setMinHeight(dp(p.c,48));
        enabled.setChecked(current.enabled);
        p.box.addView(enabled);
        p.label(text(a,"Marge avant et après en ms (0 à 10 000)","Margin on each side in ms (0 to 10,000)"));
        EditText margin = p.area(String.valueOf(current.margin),"250");
        margin.setMinLines(1);
        margin.setSingleLine(true);
        margin.setInputType(InputType.TYPE_CLASS_NUMBER);
        margin.setContentDescription(text(a,"Marge en millisecondes","Margin in milliseconds"));
        p.label(text(a,"Quand la liste est active, le patch tente de bloquer tous les aperçus automatiques du flux et ceux de la barre des vidéos enregistrées.",
            "When active, the patch tries to block autoplay across the feed and seek previews on saved videos."));
        p.button(text(a,"Synchroniser mes appareils","Sync my devices"),() -> fr.nesquik.sync.Cloud.settings(a));
        Dialog[] holder = new Dialog[1];
        p.button(text(a,"Exporter le JSON dans le presse-papiers","Copy JSON backup"),() -> {
            try { copy(a,current.encode()); } catch (Exception ex) { message(a,"Erreur JSON","JSON error"); }
        });
        p.button(text(a,"Restaurer une sauvegarde JSON","Restore JSON backup"),() -> {
            holder[0].dismiss();
            Panel restore = new Panel(a,text(a,"Restaurer la sauvegarde","Restore backup"));
            restore.label(text(a,"Cette action remplacera toutes les vidéos et les réglages.",
                    "This replaces all saved videos and settings."));
            EditText field = restore.area("","JSON");
            restore.show(text(a,"Remplacer","Replace"),() -> {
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
        p.section(text(a,"Vidéos enregistrées","Saved videos")+"  ·  "+current.videos.size());
        for (Map.Entry<String,Segments> entry : current.videos.entrySet()) {
            String id = entry.getKey();
            p.button(id+"   ·   "+entry.getValue().size(),() -> { holder[0].dismiss(); edit(a,id); });
        }
        holder[0] = p.show(text(a,"Appliquer","Apply"),() -> {
            try {
                int ms = Integer.parseInt(margin.getText().toString());
                if (ms<0 || ms>10000) throw new IllegalArgumentException();
                Segments.Library next = Segments.Library.decode(Blocker.data(a).encode());
                next.enabled = enabled.isChecked();
                next.margin = ms;
                Blocker.save(a,next);
                return true;
            } catch (Exception ex) { margin.setError("0 – 10000"); return false; }
        });
    }
}
