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
import android.view.KeyEvent;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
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

    static final class CenteredEye extends ImageSpan {
        CenteredEye(BitmapDrawable icon){super(icon);}
        @Override public int getSize(Paint p,CharSequence t,int a,int b,Paint.FontMetricsInt fm){
            if(fm!=null)p.getFontMetricsInt(fm);
            return Math.round(p.getTextSize()*1.14f);
        }
        @Override public void draw(Canvas canvas,CharSequence t,int a,int b,float x,int top,int y,int bottom,Paint p){
            android.graphics.drawable.Drawable d=getDrawable();
            float size=getSize(p,t,a,b,null);
            float center=y+(p.ascent()+p.descent())*.5f;
            int saved=canvas.save();
            canvas.translate(x,center-size*.5f);
            canvas.scale(size/d.getBounds().width(),size/d.getBounds().height());
            d.draw(canvas);
            canvas.restoreToCount(saved);
        }
    }

    public static void append(AppDialogPresenter dialog, Video video) {
        append(dialog,video,false);
    }

    public static void appendPlayer(AppDialogPresenter dialog,Video video){
        append(dialog,video,true);
    }

    private static void append(AppDialogPresenter dialog,Video video,boolean player){
        if (dialog == null || video == null || !Segments.valid(video.videoId)) return;
        String id = video.videoId;
        Context c = dialog.getContext();
        if (c == null) return;
        SharedPreferences prefs = Store.prefs(c);
        String raw = prefs.getString(Store.key(id),null);
        int count = raw == null || raw.isEmpty() ? 0 : 1+countLines(raw);
        String state = count == 0 ? "" : "  ·  "+count+(count == 1 ? " passage" : " passages");
        SpannableString title = new SpannableString("   "+TITLE+state);
        title.setSpan(new CenteredEye(icon(c)),0,1,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        dialog.appendSingleButton(UiOptionItem.from(title,null,option -> {
            if(player && LiveEdit.launch(dialog,id))return;
            Context active = dialog.getContext();
            if (active instanceof Activity && !((Activity)active).isFinishing()) open((Activity)active,id);
        }));
    }

    private static int countLines(String text) {
        int n=0;
        for(int i=0;i<text.length();i++) if(text.charAt(i)=='\n') n++;
        return n;
    }

    static AlertDialog.Builder panel(Context c) {
        return new AlertDialog.Builder(c,android.R.style.Theme_Material_Dialog_Alert);
    }

    static void open(Activity host, String id) {
        open(host,id,null);
    }

    static void open(Activity host,String id,LiveEdit live) {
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
        SpannableString legend=new SpannableString("● Masquer     ● Sauter     ·     Une plage par ligne");
        legend.setSpan(new android.text.style.ForegroundColorSpan(Timeline.MASK),0,1,33);
        int dot=legend.toString().lastIndexOf('●');
        legend.setSpan(new android.text.style.ForegroundColorSpan(Timeline.SKIP),dot,dot+1,33);
        info.setText(legend);
        info.setTextColor(0xffc7d1d1);
        info.setTextSize(14);
        form.addView(info);
        Button here=null;
        if(live!=null){
            here=new Button(c,null,android.R.attr.borderlessButtonStyle);
            here.setAllCaps(false);
            here.setText("Régler la zone à "+Segments.clock(live.at));
            form.addView(here);
        }

        // A normal Android text editor keeps the platform InputConnection intact.
        // Do not filter intermediate IME compositions or read the phone clipboard.
        EditText text = new EditText(c);
        text.setId(View.generateViewId());
        text.setSingleLine(false);
        text.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        text.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_FLAG_NO_FULLSCREEN
                | EditorInfo.IME_ACTION_NONE);
        text.setShowSoftInputOnFocus(true);
        text.setContentDescription("Passages à masquer, une plage par ligne");
        text.setTypeface(Typeface.MONOSPACE);
        text.setTextSize(18);
        text.setMinLines(2);
        text.setMaxLines(4);
        text.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
        text.setVerticalScrollBarEnabled(true);
        text.setHint("00:12-00:27\n02:40-02:42\n01:04:15-01:04:39");
        text.setText(raw);
        text.setSelection(text.length());
        form.addView(text);

        LinearLayout row=new LinearLayout(c);
        Button actions=new Button(c, null, android.R.attr.borderlessButtonStyle);
        actions.setText("Passages et zones");
        actions.setAllCaps(false);
        Button copy=new Button(c, null, android.R.attr.borderlessButtonStyle);
        copy.setText("Copier la liste");
        copy.setAllCaps(false);
        row.addView(actions,new LinearLayout.LayoutParams(0,-2,1.15f));
        row.addView(copy,new LinearLayout.LayoutParams(0,-2,1));
        form.addView(row);
        actions.setOnClickListener(v -> {
            InputMethodManager keyboard=(InputMethodManager)c.getSystemService(Context.INPUT_METHOD_SERVICE);
            if(keyboard!=null)keyboard.hideSoftInputFromWindow(text.getWindowToken(),0);
            Actions.choose(text);
        });
        copy.setOnClickListener(v -> Actions.copy(c,text.getText().toString()));
        CheckBox enabled = new CheckBox(c);
        enabled.setText("Masques et sauts actifs sur cette TV");
        enabled.setChecked(prefs.getBoolean("enabled",true));
        form.addView(enabled);
        AlertDialog box = builder.setIcon(icon(c)).setTitle(TITLE).setView(scroll)
                .setPositiveButton("Enregistrer",null).setNegativeButton("Annuler",null)
                .setNeutralButton("Effacer",null).create();
        box.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | (live==null ? WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE
                : WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN));
        if(live!=null){
            live.editor=box;
            text.setTag(live);
            here.setOnClickListener(v -> live.here(text));
        }
        box.show();
        Button save = box.getButton(AlertDialog.BUTTON_POSITIVE);
        Button clear = box.getButton(AlertDialog.BUTTON_NEUTRAL);
        clear.setOnClickListener(v -> {
            text.setText("");
            text.setError(null);
            save.requestFocus();
        });
        text.setOnKeyListener((v,key,event) -> {
            if (key != KeyEvent.KEYCODE_DPAD_DOWN || event.getAction()!=KeyEvent.ACTION_DOWN) return false;
            Layout layout = text.getLayout();
            int cursor = text.getSelectionEnd();
            if (layout == null || cursor < 0 || layout.getLineForOffset(cursor)<layout.getLineCount()-1) return false;
            return actions.requestFocus();
        });
        enabled.setOnKeyListener((v,key,event) -> key == KeyEvent.KEYCODE_DPAD_DOWN
                && event.getAction()==KeyEvent.ACTION_DOWN && save.requestFocus());
        save.setOnClickListener(v -> {
            try {
                String value = text.getText().toString();
                Store.save(prefs,id,value,enabled.isChecked(),false,250);
                box.dismiss();
                Toast.makeText(host,prefs.contains(Store.key(id)) ? "Passages enregistrés" : "Aucun passage enregistré",
                        Toast.LENGTH_SHORT).show();
            } catch (IllegalArgumentException ex) {
                text.requestFocus();
                text.setError("MAX".equals(ex.getMessage()) ? "Liste trop longue" : "Plage invalide à la ligne "+ex.getMessage());
            }
        });
        if(here!=null){
            here.setFocusableInTouchMode(true);
            here.requestFocus();
            return;
        }
        text.requestFocus();
        text.post(() -> {
            if (!box.isShowing() || !text.hasFocus()) return;
            InputMethodManager keyboard=(InputMethodManager)c.getSystemService(Context.INPUT_METHOD_SERVICE);
            if(keyboard!=null)keyboard.showSoftInput(text,InputMethodManager.SHOW_IMPLICIT);
        });
    }
}
