package fr.nesquik.visual;

import android.content.Context;
import android.content.SharedPreferences;
import fr.nesquik.sync.Cloud;
import java.util.*;

final class Link implements Cloud.Local {
    private final Context app;
    Link(Context c){app=c.getApplicationContext();}
    static SharedPreferences flags(Context c){
        return c.getSharedPreferences("nesquik.visual.reviewed",0);
    }
    static boolean reviewed(Context c,String id){return flags(c).getBoolean(id,false);}
    static void review(Context c,String id,boolean yes){
        SharedPreferences.Editor change=flags(c).edit();
        if(yes)change.putBoolean(id,true);else change.remove(id);
        change.apply();
        Cloud.changed();
    }
    public String normalize(String text){return Segments.parse(text).toString().replace(" - ","-");}
    public Map<String,String> snapshot(){
        Map<String,String> rows=new TreeMap<>();
        for(String id:flags(app).getAll().keySet())if(Segments.valid(id))rows.put(id,"");
        for(Map.Entry<String,Segments> entry:Blocker.data(app).videos.entrySet())
            rows.put(entry.getKey(),entry.getValue().toString().replace(" - ","-"));
        return rows;
    }
    public void replace(Map<String,String> rows)throws Exception{
        Segments.Library old=Blocker.data(app), next=new Segments.Library();
        next.enabled=old.enabled;
        next.margin=old.margin;
        SharedPreferences.Editor change=flags(app).edit().clear();
        for(Map.Entry<String,String> entry:rows.entrySet()){
            if(entry.getValue().isEmpty())change.putBoolean(entry.getKey(),true);
            else next.videos.put(entry.getKey(),Segments.parse(entry.getValue()));
        }
        Blocker.write(app,next);
        change.apply();
    }
}
