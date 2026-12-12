package fr.nesquik.sync;
import java.util.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.io.*;
public class SyncTest {
    static String id="T1234567890",other="Z1234567890",a="00:12-00:27",b="00:42-00:44";
    static Replica.Parser parser;
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        var cls=Class.forName("fr.nesquik.tv.Segments");
        var parse=cls.getDeclaredMethod("parse",String.class);
        parse.setAccessible(true);
        parser=text->{try{return parse.invoke(null,text).toString();}catch(Exception e){throw new IllegalArgumentException(e);}};
        String auth = new String(System.in.readAllBytes(),StandardCharsets.UTF_8).trim();
        Remote.Endpoint db=(suffix,data,tag)->Remote.http(
            new URL("http://127.0.0.1:19000/segments/alice"+suffix+".json?ns=demo-nesquik&auth="+auth),
            data==null?"GET":"PUT",data,tag,suffix.isEmpty() && data==null);
        Replica first=Replica.decode("null",parser);
        Replica tv=Remote.exchange(db,first,Map.of(),parser);
        check(tv.visible().size()==1);
        Replica phone=Remote.exchange(db,first,Map.of(id,a),parser);
        check(phone.visible().size()==2);
        tv=Remote.exchange(db,tv,tv.visible(),parser);
        check(a.equals(tv.visible().get(id)));
        Map<String,String> edit=tv.visible();
        edit.put(id,b);
        edit.put(other,"");
        tv=Remote.exchange(db,tv,edit,parser);
        phone=Remote.exchange(db,phone,phone.visible(),parser);
        check(phone.visible().equals(edit));
        edit.remove(id);
        phone=Remote.exchange(db,phone,edit,parser);
        tv=Remote.exchange(db,tv,tv.visible(),parser);
        check(!tv.visible().containsKey(id));
        check(!Remote.exchange(db,first,Map.of(id,a),parser).visible().containsKey(id));
        edit.put(id,a);
        tv=Remote.exchange(db,tv,edit,parser);
        edit.put(id,b);
        phone=Remote.exchange(db,phone,edit,parser);
        check((a+"\n"+b).equals(phone.visible().get(id)));
        Replica saved=Replica.decode(phone.encode(),parser);
        check(Remote.exchange(db,saved,saved.visible(),parser)==saved);
        final Replica stale=phone;
        int[] attempts={0};
        Remote.Endpoint race=(suffix,data,tag)->{
            if(data!=null && attempts[0]++==0){
                Map<String,String> newValue=stale.visible();
                newValue.put(other,b);
                Remote.exchange(db,stale,newValue,parser);
            }
            return db.request(suffix,data,tag);
        };
        edit=phone.visible();
        edit.remove(id);
        phone=Remote.exchange(race,phone,edit,parser);
        check(attempts[0]==2 && !phone.visible().containsKey(id) && b.equals(phone.visible().get(other)));
        System.out.println("OK — two replicas, add, edit, reviewed, delete, reconnect, conflicting intervals and ETag retry");
    }
}
