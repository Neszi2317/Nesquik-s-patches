import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.*;
import java.util.Locale;

final class NesOptions {
    static final int TOP=0, NAV=1, INPUT=2, SIDE=3, DOT=4, MENU=5;
    static final String[] NAMES={"Réfraction","Grossissement","Aberration chromatique","Transparence",
        "Flou","Reflets","Goutte","Élasticité","Vitesse"};
    static final String[] EN={"Refraction","Magnification","Chromatic aberration","Transparency",
        "Blur","Highlights","Droplet","Elasticity","Speed"};
    static final String[] GROUP={"Barre supérieure","Navigation","Rédaction","Menu latéral","Dots","Menus flottants"};
    static final String[] GROUP_EN={"Top bar","Navigation","Composer","Sidebar","Dots","Floating menus"};
    static final int[][] PRESETS={
        {36,32,25,54,30,44,32,42,87},
        {68,67,60,67,41,70,69,67,95},
        {97,94,91,79,35,102,93,90,100},
        {130,120,143,92,25,128,119,124,111}
    };
    final int[] value=PRESETS[2].clone();
    final boolean[] enabled=new boolean[6];
    final SharedPreferences store;
    NesOptions(Context ctx){
        store=ctx.getSharedPreferences("nesquik.optics.v1",Context.MODE_PRIVATE);
        for(int i=0;i<6;i++)enabled[i]=store.getBoolean("g"+i,true);
        for(int i=0;i<9;i++)value[i]=store.getInt("p"+i,value[i]);
    }
    float p(int i){return .01f*value[i];}
    void show(Context ctx,Runnable apply){
        boolean fr="fr".equals(Locale.getDefault().getLanguage());
        ScrollView scroll=new ScrollView(ctx);
        LinearLayout box=new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad=(int)(ctx.getResources().getDisplayMetrics().density*20);
        box.setPadding(pad,pad/2,pad,pad/2);scroll.addView(box);
        LinearLayout presets=new LinearLayout(ctx);
        presets.setOrientation(LinearLayout.VERTICAL);box.addView(presets);
        SeekBar[] levels=new SeekBar[9];
        for(int i=0;i<9;i++){
            final int k=i;
            TextView label=new TextView(ctx);box.addView(label);
            SeekBar s=levels[i]=new SeekBar(ctx);box.addView(s);
            s.setMax(i==3?100:150);s.setMin(i==8?40:0);
            s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                public void onStartTrackingTouch(SeekBar s){}
                public void onStopTrackingTouch(SeekBar s){}
                public void onProgressChanged(SeekBar s,int n,boolean user){
                    label.setText((fr?NAMES:EN)[k]+"   "+n+" %");
                }
            });
            s.setProgress(value[i]);label.setText((fr?NAMES:EN)[i]+"   "+value[i]+" %");
        }
        for(int i=0;i<4;i++){
            final int preset=i;
            Button b=new Button(ctx);
            b.setText((fr?new String[]{"Subtil","Équilibré","iOS","Intense"}:
                new String[]{"Subtle","Balanced","iOS","Intense"})[i]);
            b.setOnClickListener(v->{for(int k=0;k<levels.length;k++)levels[k].setProgress(PRESETS[preset][k]);});
            presets.addView(b);
        }
        CheckBox[] groups=new CheckBox[6];
        for(int i=0;i<6;i++){
            CheckBox c=groups[i]=new CheckBox(ctx);
            c.setText((fr?GROUP:GROUP_EN)[i]);c.setChecked(enabled[i]);box.addView(c);
        }
        new AlertDialog.Builder(ctx).setTitle("Liquid Glass · Nesquik").setView(scroll)
            .setNegativeButton(android.R.string.cancel,null)
            .setPositiveButton(android.R.string.ok,(dialog,which)->{
                SharedPreferences.Editor edit=store.edit();
                for(int i=0;i<9;i++)edit.putInt("p"+i,value[i]=levels[i].getProgress());
                for(int i=0;i<6;i++)edit.putBoolean("g"+i,enabled[i]=groups[i].isChecked());
                edit.apply();apply.run();
            }).show();
    }
}
