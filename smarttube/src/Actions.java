package fr.nesquik.tv;

import android.content.*;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.widget.*;
import java.util.List;

final class Actions {
    static void message(Context c,String s){Toast.makeText(c,s,Toast.LENGTH_SHORT).show();}
    static void copy(Context c,String value){
        if(value.trim().isEmpty()){message(c,"Rien à copier");return;}
        try {
            ClipboardManager clipboard=(ClipboardManager)c.getSystemService(Context.CLIPBOARD_SERVICE);
            if(clipboard==null)throw new IllegalStateException();
            clipboard.setPrimaryClip(ClipData.newPlainText("SmartTube",value));
            message(c,"Copié sur la TV");
        } catch(RuntimeException e){ message(c,"Presse-papiers indisponible sur cette TV"); }
    }
    static void choose(EditText text){
        Context c=text.getContext();
        List<Segments.Range> rows;
        try { rows=Segments.rows(text.getText().toString(),false); }
        catch(IllegalArgumentException ex){
            text.requestFocus();
            text.setError("MAX".equals(ex.getMessage())?"Liste trop longue":"Plage invalide à la ligne "+ex.getMessage());
            return;
        }
        if(rows.isEmpty()){text.requestFocus();message(c,"Saisis d’abord tes timecodes");return;}
        CharSequence[] options=new CharSequence[rows.size()+2];
        for(int i=0;i<rows.size();i++){
            Segments.Range r=rows.get(i);
            SpannableString item=new SpannableString("●  "+r.label()+"   ·   "+(r.zone!=null?"Zone":r.skip?"Sauter":"Masquer"));
            item.setSpan(new ForegroundColorSpan(r.skip?Timeline.SKIP:Timeline.MASK),0,1,33);
            options[i]=item;
        }
        options[rows.size()]="Tout sauter";
        options[rows.size()+1]="Tout masquer en plein écran";
        Editor.panel(c).setTitle("Choisir un passage").setItems(options,(dialog,i)->{
            if(i<rows.size()) edit(text,rows,i);
            else {
                for(int j=0;j<rows.size();j++){
                    Segments.Range r=rows.get(j);
                    rows.set(j,new Segments.Range(r.start,r.end,i==rows.size()));
                }
                update(text,rows);
            }
        }).setNegativeButton("Retour",null).show();
    }
    static void update(EditText text,List<Segments.Range> rows){
        text.setText(Segments.format(rows,true));
        text.setSelection(text.length());
        text.setError(null);
    }
    private static void edit(EditText text,List<Segments.Range> rows,int i){
        Context c=text.getContext();
        Segments.Range r=rows.get(i);
        SharedPreferences prefs=Store.prefs(c);
        String saved=prefs.getString("copiedZone","");
        String[] items={"Masquer en plein écran","Sauter","Régler la zone","Copier ce passage",
                "Copier les coordonnées","Appliquer la zone copiée","Supprimer ce passage"};
        Editor.panel(c).setTitle(r.label()).setItems(items,(d,k)->{
            Segments.Zone zone=null;
            switch(k){
                case 2:
                    LiveEdit.edit(text,r.zone,z->{
                        rows.set(i,new Segments.Range(r.start,r.end,false,z));
                        update(text,rows);
                    });
                    return;
                case 3: copy(c,Segments.format(java.util.Collections.singletonList(r),true));return;
                case 4:
                    if(r.zone==null){message(c,"Définis d’abord une zone");return;}
                    prefs.edit().putString("copiedZone",r.zone.toString()).apply();
                    copy(c,r.zone.toString());return;
                case 5:
                    if(saved.isEmpty()){message(c,"Copie d’abord les coordonnées d’une zone");return;}
                    zone=Segments.parse("00:00-00:01 "+saved).range(0).zone;
                    break;
                case 6:rows.remove(i);update(text,rows);return;
            }
            rows.set(i,new Segments.Range(r.start,r.end,k==1,zone));
            update(text,rows);
        }).setNegativeButton("Retour",null).show();
    }
}
