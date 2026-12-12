package fr.nesquik.sync;

import org.json.*;
import java.io.*;
import java.net.*;
import java.util.*;
import static java.nio.charset.StandardCharsets.UTF_8;

final class Remote {
    static final class Reply {
        final String body,etag;
        final int code;
        Reply(int code,String body,String etag){this.code=code;this.body=body;this.etag=etag;}
    }
    interface Endpoint { Reply request(String suffix,String data,String match) throws Exception; }
    static Reply http(URL url,String method,String data,String match,boolean getTag) throws Exception {
        HttpURLConnection c=(HttpURLConnection)url.openConnection();
        try{
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(7000);
            c.setReadTimeout(10000);
            c.setUseCaches(false);
            c.setRequestMethod(method);
            if(getTag)c.setRequestProperty("X-Firebase-ETag","true");
            if(match!=null)c.setRequestProperty("If-Match",match);
            if(data!=null){
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type",data.startsWith("grant_type=") ? "application/x-www-form-urlencoded" : "application/json; charset=utf-8");
                byte[] bytes=data.getBytes(UTF_8);
                c.setFixedLengthStreamingMode(bytes.length);
                try(OutputStream out=c.getOutputStream()){out.write(bytes);}
            }
            int code=c.getResponseCode();
            if(code!=200)return new Reply(code,"",null);
            ByteArrayOutputStream buf=new ByteArrayOutputStream();
            try(InputStream in=c.getInputStream()){
                byte[] tmp=new byte[8192]; int n;
                while((n=in.read(tmp))!=-1) {
                    if(buf.size()+n>1000000)throw new IOException("size");
                    buf.write(tmp,0,n);
                }
            }
            return new Reply(code,buf.toString("UTF-8"),c.getHeaderField("ETag"));
        } finally { c.disconnect(); }
    }
    static Replica exchange(Endpoint db,Replica base,Map<String,String> local,Replica.Parser parser) throws Exception {
        if(!base.revision.isEmpty() && local.equals(base.visible())){
            Reply r=db.request("/revision",null,null);
            if(r.code==200 && r.body.trim().equals(JSONObject.quote(base.revision)))return base;
            if(r.code!=200)throw new IOException("read "+r.code);
        }
        for(int i=0;i<4;i++){
            Reply r=db.request("",null,null);
            if(r.code!=200 || r.etag==null)throw new IOException("read "+r.code);
            Replica cloud=Replica.decode(r.body.trim(),parser);
            if(cloud.revision.isEmpty() && !base.revision.isEmpty())throw new IOException("reset");
            Replica merged=Replica.merge(base,local,cloud,parser);
            if(merged==cloud)return cloud;
            Reply put=db.request("",merged.encode(),r.etag);
            if(put.code==200)return merged;
            if(put.code!=412)throw new IOException("write "+put.code);
        }
        throw new IOException("busy");
    }
}
