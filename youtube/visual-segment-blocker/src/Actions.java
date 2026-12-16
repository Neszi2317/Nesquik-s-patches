package fr.nesquik.visual;

import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.inputmethod.InputMethodManager;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.List;

import static fr.nesquik.visual.Editor.text;

/** The text field is the source of truth. No parallel list of choices can go stale. */
final class Actions {
    private static final int PAGE = 8;
    private final Panel p;
    private final EditText field;
    private final LinearLayout defaults, details;
    private final Button toggle;
    private final TextView count;
    private final String mask, skip, id;
    private boolean expanded, defaultSkip;
    private int page;
    private final Runnable redraw = this::render;

    Actions(Panel panel, EditText input, String videoId, TextView counter) {
        count = counter;
        id = videoId;
        p = panel;
        field = input;
        mask = text(p.c,"Masquer","Mask");
        skip = text(p.c,"Passer","Skip");
        p.section(text(p.c,"Action par défaut","Default action"));
        p.label(text(p.c,"Pour un cache partiel, choisis « Zone » dans les options de chaque passage.",
                "Choose “Area” under Customize segments to mask part of the picture."));
        defaults = column();
        toggle = p.pill("",false,() -> {
            expanded = !expanded;
            if (expanded) {
                InputMethodManager keyboard = p.c.getSystemService(InputMethodManager.class);
                if (keyboard != null) keyboard.hideSoftInputFromWindow(field.getWindowToken(),0);
            }
            render();
        });
        toggle.setBackground(null);
        p.box.addView(toggle);
        details = column();
        updateCount(input.getText());
        choose(false);
        field.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s,int start,int count,int after) {}
            public void onTextChanged(CharSequence s,int start,int before,int count) {}
            public void afterTextChanged(Editable s) {
                updateCount(s);
                // Don't let a tap act on a previous paste while the user is typing.
                details.removeAllViews();
                field.removeCallbacks(redraw);
                field.postDelayed(redraw,150);
            }
        });
    }

    private void updateCount(CharSequence input) {
        int n=0;
        boolean blank=true;
        for (int i=0;i<input.length();i++) {
            char c=input.charAt(i);
            if (c=='\n' || c=='\r') blank=true;
            else if (blank && !Character.isWhitespace(c) && c!='\uFEFF') {
                blank=false;
                ++n;
            }
        }
        count.setText(id + "   ·   " + n + text(p.c,n>1 ? " passages" : " passage",
                n==1 ? " segment" : " segments"));
    }

    private LinearLayout column() {
        LinearLayout group = new LinearLayout(p.c);
        group.setOrientation(LinearLayout.VERTICAL);
        p.box.addView(group);
        return group;
    }

    private void swatch(Button button, boolean skip) {
        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);
        dot.setSize(p.dp(10),p.dp(10));
        dot.setColor(skip ? Markers.SKIP : Markers.MASK);
        button.setCompoundDrawablePadding(p.dp(4));
        button.setCompoundDrawablesRelativeWithIntrinsicBounds(dot,null,null,null);
    }

    private void choose(boolean value) {
        defaultSkip = value;
        defaults.removeAllViews();
        Button m = p.pill(mask+" (M)",!value,() -> choose(false));
        Button s = p.pill(skip+" (S)",value,() -> choose(true));
        swatch(m,false);
        swatch(s,true);
        m.setSelected(!value);
        s.setSelected(value);
        p.row(defaults,m,s,1f,6);
        render();
    }

    Segments parse() { return Segments.parse(field.getText().toString(), defaultSkip); }

    String forCopy() {
        // Copy the explicit choices, even if the receiving editor defaults to Mask.
        return Segments.format(Segments.rows(field.getText().toString(),defaultSkip),true);
    }

    private void render() {
        field.removeCallbacks(redraw);
        details.removeAllViews();
        toggle.setText(text(p.c,"Personnaliser les passages","Customize segments") + (expanded ? "  ▴" : "  ▾"));
        if (!expanded) return;
        String raw = field.getText().toString();
        List<Segments.Range> rows;
        try {
            rows = Segments.rows(raw,defaultSkip);
        } catch (IllegalArgumentException ex) {
            hint(Editor.invalid(p.c,ex));
            return;
        }
        if (rows.isEmpty()) {
            hint(text(p.c,"Colle tes horaires pour choisir une action par ligne.",
                    "Paste ranges to choose an action per line."));
            return;
        }
        p.row(details,p.pill(text(p.c,"Tout masquer","Mask all"),false,() -> mark(raw,-1,"M")),
                p.pill(text(p.c,"Tout passer","Skip all"),false,() -> mark(raw,-1,"S")),1f,2);
        page = Math.min(page,(rows.size()-1)/PAGE);
        int start = page * PAGE;
        int end = Math.min(start + PAGE,rows.size());
        for (int i=start; i<end; ++i) {
            int index = i;
            Segments.Range range = rows.get(i);
            LinearLayout row = new LinearLayout(p.c);
            row.setGravity(Gravity.CENTER_VERTICAL);
            TextView time = new TextView(p.c);
            time.setTextColor(p.ink);
            time.setTextSize(14);
            time.setText(range.label());
            row.addView(time,new LinearLayout.LayoutParams(0,-2,1.42f));
            Button action = p.pill(range.zone!=null ? text(p.c,"Entier","Full") : range.skip ? skip : mask,range.skip,
                    () -> mark(raw,index,range.skip || range.zone!=null ? "M" : "S"));
            if (range.zone==null) swatch(action,range.skip);
            action.setSelected(range.skip);
            action.setContentDescription(range.label() + ", " + action.getText());
            row.addView(action,new LinearLayout.LayoutParams(0,-2,1f));
            Button zone=p.pill(text(p.c,"Zone","Area"),range.zone!=null,
                    () -> ZoneEditor.open(p,id,range.zone,z -> mark(raw,index,z.toString())));
            if (range.zone!=null) swatch(zone,false);
            zone.setSelected(range.zone!=null);
            zone.setContentDescription(range.label()+text(p.c,", Définir la zone",", Set area"));
            zone.setPadding(p.dp(4),p.dp(8),p.dp(4),p.dp(8));
            LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,-2,.78f);
            params.setMarginStart(p.dp(5));
            row.addView(zone,params);
            row.setPadding(0,p.dp(6),0,0);
            details.addView(row);
        }
        if (rows.size()>PAGE) {
            Button prev = p.pill("‹",false,() -> { page--; render(); });
            Button next = p.pill("›",false,() -> { page++; render(); });
            prev.setContentDescription(text(p.c,"Précédent","Previous"));
            next.setContentDescription(text(p.c,"Suivant","Next"));
            if (page==0) prev.setVisibility(View.INVISIBLE);
            if (end==rows.size()) next.setVisibility(View.INVISIBLE);
            hint((start+1)+" – "+end+" / "+rows.size());
            p.row(details,prev,next,1f,4);
        }
    }

    private void hint(String value) {
        TextView t = new TextView(p.c);
        t.setText(value);
        t.setTextColor(p.ink);
        t.setGravity(Gravity.CENTER);
        details.addView(t);
    }

    // Only the chosen lines acquire explicit suffixes. Other lines still follow the default.
    private void mark(String raw, int index, String suffix) {
        if (!raw.contentEquals(field.getText())) return;
        String[] lines = raw.replace("\r\n","\n").replace('\r','\n').replace("\uFEFF","").split("\n",-1);
        int n=0;
        for (int i=0;i<lines.length;i++) {
            if (lines[i].trim().isEmpty()) continue;
            if (index<0 || index==n)
                lines[i]=lines[i].trim().replaceFirst("\\s*(?:[MmSs]|[Zz]\\([0-9,]+\\))$","") + " " + suffix;
            n++;
        }
        String replacement = String.join("\n",lines);
        if (replacement.length()>200000) {
            field.setError(text(p.c,"Liste trop longue","List too long"));
            return;
        }
        int cursor = Math.max(0,field.getSelectionStart());
        field.setText(replacement);
        field.setSelection(Math.min(field.length(),cursor));
        render();
    }
}
