package app.morphe.extension.newx.liquidglass;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import app.morphe.extension.crimera.settings.CustomScreenFragment;

public final class GlassFragment extends CustomScreenFragment {
    private SharedPreferences prefs;
    private LinearLayout body;

    @Override public View onCreateView(LayoutInflater inflater,ViewGroup container,Bundle state) {
        prefs=getActivity().getSharedPreferences(Glass.STORE,0);
        ScrollView root=new ScrollView(getActivity());
        body=new LinearLayout(getActivity());
        body.setOrientation(LinearLayout.VERTICAL);
        int p=(int)(18*getResources().getDisplayMetrics().density);
        body.setPadding(p,p,p,2*p);
        root.addView(body);
        text("Liquid Glass",24);
        text("Ferme complètement X puis relance-le après modification.",15);
        toggle("Activer Liquid Glass","on",true);
        toggle("Barre de navigation flottante","bar",true);
        toggle("Lentille de sélection","lens",true);
        toggle("Animer la lentille","motion",true);
        toggle("Barre supérieure flottante (rendu de X)","top",false);
        toggle("Mode économe (rendu de X)","lite",false);
        text("Le mode économe laisse X gérer le verre et suspend les réglages optiques ci-dessous.",14);
        slider("Loupe à l’appui","power",90,100," %");
        slider("Dispersion chromatique à l’appui","chroma",85,100," %");
        slider("Flou de la barre","blur",2,18," dp");
        slider("Réfraction","bend",90,100," %");
        slider("Transparence de la teinte","clear",80,100," %");
        slider("Reflets","shine",92,100," %");
        text("La désactivation rétablit les choix de X et Piko. Le sélecteur natif reste disponible.",14);
        text("Adaptation Nesquik du shader de Faizaan et Morphe · GPLv3",13);
        return root;
    }
    private TextView text(String value,int sp) {
        TextView t=new TextView(getActivity());
        t.setText(value); t.setTextSize(sp); t.setPadding(0,18,0,12); body.addView(t);
        return t;
    }
    private void toggle(String title,String key,boolean def) {
        Switch s=new Switch(getActivity());
        s.setText(title); s.setChecked(prefs.getBoolean(key,def));
        s.setMinimumHeight((int)(52*getResources().getDisplayMetrics().density));
        s.setOnCheckedChangeListener((v,on)->prefs.edit().putBoolean(key,on).apply());
        body.addView(s);
    }
    private void slider(String title,String key,int def,int max,String suffix) {
        int initial=prefs.getInt(key,def);
        TextView t=text(title+"  "+initial+suffix,16);
        SeekBar s=new SeekBar(getActivity());
        s.setContentDescription(title); s.setMax(max); s.setProgress(initial);
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){}
            public void onProgressChanged(SeekBar s,int v,boolean user) {
                t.setText(title+"  "+v+suffix);
                if(user) prefs.edit().putInt(key,v).apply();
            }
        });
        body.addView(s);
    }
    @Override public void onDestroyView() { body=null; super.onDestroyView(); }
}
