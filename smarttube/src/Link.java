package fr.nesquik.tv;
import android.content.*;
import java.util.*;
import fr.nesquik.sync.Cloud;
public final class Link implements Cloud.Local {
    private final SharedPreferences data;
    private Link(Context c){data=Store.prefs(c);}
    public static void start(Context c){Cloud.start(c,new Link(c));}
    public String normalize(String raw){return Segments.parse(raw).toString();}
    public Map<String,String> snapshot(){
        Map<String,String> result=new TreeMap<>();
        for(Map.Entry<String,?> entry:data.getAll().entrySet()){
            String k=entry.getKey();
            if(k.startsWith("video.") && Segments.valid(k.substring(6))) result.put(k.substring(6),(String)entry.getValue());
        }
        return result;
    }
    public void replace(Map<String,String> rows){
        SharedPreferences.Editor editor=data.edit();
        for(String id:snapshot().keySet())if(!rows.containsKey(id))editor.remove(Store.key(id));
        for(Map.Entry<String,String> e:rows.entrySet())editor.putString(Store.key(e.getKey()),e.getValue());
        editor.apply();
    }
}
