package fr.nesquik.tv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.graphics.drawable.BitmapDrawable;
import android.text.*;
import android.text.style.ImageSpan;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;

public final class Editor {
    private static final String TITLE = "Masquer des passages";

    private static BitmapDrawable icon(Context c) {
        int n = (int)(24*c.getResources().getDisplayMetrics().density+0.5f);
        Bitmap b = Bitmap.createBitmap(n,n,Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(b);
        canvas.scale(n/24f,n/24f);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.WHITE);
        p.setStrokeWidth(1.8f);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        Path eye = new Path();
        eye.moveTo(2,12);
        eye.quadTo(12,-1,22,12);
        eye.quadTo(12,25,2,12);
        canvas.drawPath(eye,p);
        canvas.drawCircle(12,12,3,p);
        p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
        p.setStrokeWidth(4.5f);
        canvas.drawLine(3,3,21,21,p);
        p.setXfermode(null);
        p.setStrokeWidth(2);
        canvas.drawLine(3,3,21,21,p);
        BitmapDrawable d = new BitmapDrawable(c.getResources(),b);
        d.setBounds(0,0,n,n);
        return d;
    }

    public static void append(AppDialogPresenter dialog, Video video) {
        if (video == null || !Segments.valid(video.videoId)) return;
        String id = video.videoId;
        Context c = dialog.getContext();
        if (c == null) return;
        SharedPreferences prefs = Store.prefs(c);
        String raw = prefs.getString(Store.key(id),null);
        String state = raw == null ? "" : raw.isEmpty() ? "  ·  Vérifiée" : "  ·  "+(1+countLines(raw))+" plage(s)";
        SpannableString title = new SpannableString("   "+TITLE+state);
        title.setSpan(new ImageSpan(icon(c),ImageSpan.ALIGN_BASELINE),0,1,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        dialog.appendSingleButton(UiOptionItem.from(title,null,option -> {
            Context active = dialog.getContext();
            if (active instanceof Activity && !((Activity)active).isFinishing()) open((Activity)active,id);
        }));
    }

    private static int countLines(String text) {
        int n=0;
        for(int i=0;i<text.length();i++) if(text.charAt(i)=='\n') n++;
        return n;
    }

    private static AlertDialog.Builder panel(Context c) {
        return new AlertDialog.Builder(c,android.R.style.Theme_Material_Dialog_Alert);
    }

    static void open(Activity host, String id) {
        SharedPreferences prefs = Store.prefs(host);
        String raw = prefs.getString(Store.key(id),null);
        AlertDialog.Builder builder = panel(host);
        Context c = builder.getContext();
        ScrollView scroll = new ScrollView(c);
        LinearLayout form = new LinearLayout(c);
        form.setOrientation(LinearLayout.VERTICAL);
        int pad = (int)(22*c.getResources().getDisplayMetrics().density);
        form.setPadding(pad,0,pad,0);
        scroll.addView(form);
        TextView info = new TextView(c);
        info.setText(id+"   ·   "+(raw==null ? "Non analysée" : raw.isEmpty() ? "Analysée sans passage" : "Passages enregistrés"));
        form.addView(info);
        EditText text = new EditText(c);
        text.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        text.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        text.setTypeface(Typeface.MONOSPACE);
        text.setTextSize(17);
        text.setMinLines(2);
        text.setMaxLines(4);
        text.setHint("00:12-00:27\n01:02:40-01:02:42");
        text.setText(raw);
        form.addView(text);
        LinearLayout buttons = new LinearLayout(c);
        form.addView(buttons);
        Button add = new Button(c);
        add.setText("Ajouter");
        buttons.addView(add,new LinearLayout.LayoutParams(0,-2,1));
        add.setOnClickListener(v -> addRange(host,text));
        Button clear = new Button(c);
        clear.setText("Vider");
        buttons.addView(clear,new LinearLayout.LayoutParams(0,-2,1));
        clear.setOnClickListener(v -> text.setText(""));
        CheckBox enabled = new CheckBox(c);
        enabled.setText("Activer le masquage sur cet appareil");
        enabled.setChecked(prefs.getBoolean("enabled",true));
        form.addView(enabled);
        CheckBox reviewed = new CheckBox(c);
        reviewed.setText("Si la liste est vide, marquer comme analysée");
        reviewed.setChecked(raw != null && raw.isEmpty());
        form.addView(reviewed);
        CheckBox margin = new CheckBox(c);
        margin.setText("Marge de sécurité de 250 ms de chaque côté");
        margin.setChecked(prefs.getInt("margin",250)>0);
        form.addView(margin);
        Button sync = new Button(c);
        sync.setText("Synchroniser mes appareils");
        sync.setOnClickListener(v -> fr.nesquik.sync.Cloud.settings(host));
        form.addView(sync);
        AlertDialog box = builder.setIcon(icon(c)).setTitle(TITLE).setView(scroll)
                .setPositiveButton("Enregistrer",null).setNegativeButton("Annuler",null).create();
        box.show();
        box.getButton(-1).setOnClickListener(v -> {
            try {
                if (!java.util.Objects.equals(raw,prefs.getString(Store.key(id),null))) {
                    Toast.makeText(host,"Liste modifiée sur un autre appareil. Rouvre la fiche.",Toast.LENGTH_LONG).show();
                    return;
                }
                Store.save(prefs,id,text.getText().toString(),enabled.isChecked(),reviewed.isChecked(),margin.isChecked()?250:0);
                box.dismiss();
                Toast.makeText(host,"Passages enregistrés",Toast.LENGTH_SHORT).show();
            } catch (IllegalArgumentException ex) {
                text.requestFocus();
                text.setError("MAX".equals(ex.getMessage()) ? "Liste trop longue" : "Plage invalide à la ligne "+ex.getMessage());
            }
        });
        add.requestFocus();
    }

    private static EditText digits(Context c,String hint) {
        EditText input = new EditText(c);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setHint(hint);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(8)});
        return input;
    }

    private static String time(EditText input) {
        String v = input.getText().toString();
        if (v.isEmpty()) throw new IllegalArgumentException();
        while (v.length()<4) v="0"+v;
        int n=v.length();
        return (n>4?v.substring(0,n-4)+":":"")+v.substring(n-4,n-2)+":"+v.substring(n-2);
    }

    private static void addRange(Activity host,EditText text) {
        AlertDialog.Builder dialog = panel(host);
        Context c = dialog.getContext();
        LinearLayout row = new LinearLayout(c);
        int pad=(int)(22*c.getResources().getDisplayMetrics().density);
        row.setPadding(pad,0,pad,0);
        EditText a = digits(c,"Début"), b = digits(c,"Fin");
        row.addView(a,new LinearLayout.LayoutParams(0,-2,1));
        row.addView(b,new LinearLayout.LayoutParams(0,-2,1));
        AlertDialog box = dialog.setTitle("Ajouter un passage")
                .setMessage("Tape les chiffres sans séparateur.  240 = 02:40  ·  10240 = 01:02:40")
                .setView(row).setPositiveButton("Ajouter",null).setNegativeButton("Annuler",null).show();
        box.getButton(-1).setOnClickListener(v -> {
            try {
                String range=Segments.parse(time(a)+"-"+time(b)).toString();
                if(text.length()>0 && text.getText().charAt(text.length()-1)!='\n') text.append("\n");
                text.append(range);
                box.dismiss();
            } catch (IllegalArgumentException ex) {
                b.requestFocus();
                b.setError("Vérifie les temps et l’ordre des bornes");
            }
        });
    }
}
