package fr.nesquik.sync;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import org.json.JSONObject;
import java.io.IOException;
import java.net.URL;
import java.security.KeyStore;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Firebase end-user credentials only. No password persisted. */
final class Session implements Remote.Endpoint {
    private static final String ALIAS="nesquik.segments.firebase.v1";
    private static final String KEYSTORE="AndroidKeyStore";
    final String host,key,uid;
    String refresh;
    private String token;
    private long expires;
    Session(String host,String key,String uid,String refresh) {
        if(!host.matches("[a-z0-9-]+(?:\\.[a-z0-9-]+)?\\.(?:firebaseio\\.com|firebasedatabase\\.app)") ||
                !key.matches("[a-zA-Z0-9_-]{20,100}") || !uid.matches("[a-zA-Z0-9_-]{1,128}") || refresh.isEmpty())
            throw new IllegalArgumentException();
        this.host=host;this.key=key;this.uid=uid;this.refresh=refresh;
    }
    private static JSONObject post(String endpoint,JSONObject body)throws Exception {
        Remote.Reply r=Remote.http(new URL(endpoint),"POST",body.toString(),null,false);
        if(r.code!=200)throw new IOException("login");
        return new JSONObject(r.body);
    }
    static Session login(String url,String api,String email,String password)throws Exception{
        String host=url.replaceFirst("^https://","").replaceFirst("/$","");
        if(!api.matches("[a-zA-Z0-9_-]{20,100}"))throw new IllegalArgumentException();
        JSONObject r=post("https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key="+api,
                new JSONObject().put("email",email).put("password",password).put("returnSecureToken",true));
        Session s=new Session(host,api,r.getString("localId"),r.getString("refreshToken"));
        s.token=r.getString("idToken");
        s.expires=android.os.SystemClock.elapsedRealtime()+3000000;
        if(s.request("/revision",null,null).code!=200)throw new IOException("rules");
        return s;
    }
    public Remote.Reply request(String suffix,String data,String match)throws Exception{
        long now=android.os.SystemClock.elapsedRealtime();
        if(token==null || now>=expires){
            Remote.Reply reply=Remote.http(new URL("https://securetoken.googleapis.com/v1/token?key="+key),
                    "POST","grant_type=refresh_token&refresh_token="+java.net.URLEncoder.encode(refresh,"UTF-8"),null,false);
            if(reply.code!=200)throw new IOException("login");
            JSONObject r=new JSONObject(reply.body);
            if(!uid.equals(r.getString("user_id")))throw new IOException("uid");
            token=r.getString("id_token");
            refresh=r.getString("refresh_token");
            expires=now+3000000;
        }
        URL url=new URL("https://"+host+"/segments/"+uid+suffix+".json?auth="+java.net.URLEncoder.encode(token,"UTF-8"));
        Remote.Reply result=Remote.http(url,data==null?"GET":"PUT",data,match,data==null && suffix.isEmpty());
        if(result.code==401)token=null;
        return result;
    }
    private static SecretKey secret(boolean create)throws Exception {
        KeyStore ks=KeyStore.getInstance(KEYSTORE);
        ks.load(null);
        if(ks.containsAlias(ALIAS))return (SecretKey)ks.getKey(ALIAS,null);
        if(!create)throw new IOException("key");
        KeyGenerator g=KeyGenerator.getInstance("AES",KEYSTORE);
        g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return g.generateKey();
    }
    String seal()throws Exception{
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE,secret(true));
        byte[] ciphertext=c.doFinal(new JSONObject().put("host",host).put("key",key).put("uid",uid).put("refresh",refresh).toString().getBytes(UTF_8));
        return Base64.encodeToString(c.getIV(),Base64.NO_WRAP)+"."+Base64.encodeToString(ciphertext,Base64.NO_WRAP);
    }
    static Session open(String encoded)throws Exception{
        String[] parts=encoded.split("\\.");
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE,secret(false),new GCMParameterSpec(128,Base64.decode(parts[0],0)));
        JSONObject o=new JSONObject(new String(c.doFinal(Base64.decode(parts[1],0)),UTF_8));
        return new Session(o.getString("host"),o.getString("key"),o.getString("uid"),o.getString("refresh"));
    }
}
