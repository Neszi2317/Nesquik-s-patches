package fr.nesquik.sync;

import org.json.*;
import java.util.*;

/** Three-way merge by YouTube ID. A tombstone is different from a reviewed, empty list. */
public final class Replica {
    static final String DELETED="-";
    final String revision;
    final Map<String,String> rows;
    interface Parser { String normalize(String text); }
    Replica(String revision,Map<String,String> rows) {
        this.revision=revision; this.rows=new TreeMap<>(rows);
    }
    static Replica decode(String data,Parser parser) throws JSONException {
        Map<String,String> rows=new TreeMap<>();
        if ("null".equals(data)) return new Replica("",rows);
        JSONObject root=new JSONObject(data);
        String revision=root.getString("revision");
        if(!revision.matches("[a-f0-9-]{36}")) throw new JSONException("revision");
        if(root.has("videos")){
            JSONObject videos=root.getJSONObject("videos");
            for(Iterator<String> it=videos.keys();it.hasNext();){
                String key=it.next();
                if(!key.matches("[A-Za-z0-9_-]{11}") || !(videos.get(key) instanceof String))throw new JSONException("invalid");
                String value=videos.getString(key);
                rows.put(key,DELETED.equals(value)?value:parser.normalize(value));
            }
        }
        return new Replica(revision,rows);
    }
    String encode() throws JSONException {
        JSONObject o=new JSONObject().put("revision",revision);
        if(!rows.isEmpty())o.put("videos",new JSONObject(rows));
        String text=o.toString();
        if(text.length()>800000) throw new JSONException("limit");
        return text;
    }
    Map<String,String> visible() {
        Map<String,String> values=new TreeMap<>();
        for(Map.Entry<String,String> entry:rows.entrySet())
            if(!DELETED.equals(entry.getValue()))values.put(entry.getKey(),entry.getValue());
        return values;
    }
    static Replica merge(Replica base,Map<String,String> local,Replica remote,Parser parser) {
        Map<String,String> result=new TreeMap<>(remote.rows);
        Map<String,String> previous=base.visible();
        Set<String> keys=new TreeSet<>(local.keySet());
        keys.addAll(previous.keySet());
        for(String id:keys){
            String now=local.get(id), before=previous.get(id), cloud=remote.rows.get(id);
            if(Objects.equals(before,now))continue;
            if(now==null)now=DELETED;
            if(!Objects.equals(base.rows.get(id),cloud) && !Objects.equals(now,cloud)){
                // New device with stale local data must respect a deletion already in the cloud.
                if(base.revision.isEmpty() && DELETED.equals(cloud)) continue;
                // Concurrent edits preserve protected ranges until an explicit subsequent edit.
                if(cloud!=null && !DELETED.equals(cloud)){
                    if(DELETED.equals(now))now=cloud;
                    else now=parser.normalize(now+"\n"+cloud);
                }
            }
            result.put(id,now);
        }
        return remote.rows.equals(result)?remote:new Replica(UUID.randomUUID().toString(),result);
    }
}
