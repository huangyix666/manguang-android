package app.manguang.reader;

import java.net.*;
import java.io.*;
import java.util.Base64;
import java.security.MessageDigest;
import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;
import org.json.JSONObject;
import static java.nio.charset.StandardCharsets.UTF_8;

// Protocol and image layout adapted from jmcomic 2.7.16 (see LICENSE-jmcomic.txt).
final class Source {
    private static final String[] API={"www.cdnutc.club","www.cdnutc.cc","www.cdngwc.net"};
    private static final String[] CDN={"cdn-msp.jmdanjonproxy.vip","cdn-msp.jmdanjonproxy.xyz","cdn-msp2.jmdanjonproxy.vip"};
    private static volatile int api,cdn;
    private static final CookieManager cookies=new CookieManager(null,CookiePolicy.ACCEPT_ORIGINAL_SERVER);
    private static final String CLIENT="185Hcomic3PAPP7R";
    private static volatile boolean ready;

    static String digest(String input) throws Exception {
        byte[] bytes=MessageDigest.getInstance("MD5").digest(input.getBytes(UTF_8));
        StringBuilder out=new StringBuilder();
        for(byte b:bytes)out.append(Integer.toHexString((b&255)+256).substring(1));
        return out.toString();
    }
    private static byte[] request(String host,String path,boolean image) throws Exception {
        URL url=new URL("https://"+host+path);
        HttpURLConnection h=(HttpURLConnection)url.openConnection();
        h.setInstanceFollowRedirects(false);
        h.setUseCaches(false);
        h.setConnectTimeout(5200);
        h.setReadTimeout(9500);
        h.setRequestProperty("User-Agent","Mozilla/5.0 (Linux; Android 9; wv) AppleWebKit/537.36 Version/4.0 Chrome/91.0.4472.114 Mobile Safari/537.36");
        h.setRequestProperty("Accept-Encoding","identity");
        String time=Long.toString(System.currentTimeMillis()/1000);
        String token=digest(time+CLIENT);
        if(image){
            h.setRequestProperty("Referer","https://"+API[api]);
            h.setRequestProperty("X-Requested-With","com.JMComic3.app");
        }else{
            h.setRequestProperty("token",token);
            h.setRequestProperty("tokenparam",time+",2.1.15");
            for(String v:cookies.get(url.toURI(),h.getRequestProperties()).getOrDefault("Cookie",java.util.Collections.emptyList()))
                h.addRequestProperty("Cookie",v);
        }
        try{
            if(h.getResponseCode()!=200)throw new IOException("HTTP "+h.getResponseCode());
            if(!image)cookies.put(url.toURI(),h.getHeaderFields());
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            try(InputStream in=h.getInputStream()){
                byte[] buf=new byte[16384];
                for(int n;(n=in.read(buf))!=-1;){
                    if(out.size()+n>20*1024*1024)throw new IOException("Too large");
                    out.write(buf,0,n);
                }
            }
            if(image){
                if(!String.valueOf(h.getContentType()).startsWith("image/")||out.size()<100)throw new IOException("Invalid image");
                return out.toByteArray();
            }
            JSONObject res=new JSONObject(new String(out.toByteArray(),UTF_8));
            if(res.optInt("code")!=200||!(res.opt("data") instanceof String))throw new IOException("No data");
            Cipher cipher=Cipher.getInstance("AES/ECB/PKCS5Padding");
            cipher.init(Cipher.DECRYPT_MODE,new SecretKeySpec(token.getBytes(UTF_8),"AES"));
            return cipher.doFinal(Base64.getMimeDecoder().decode(res.getString("data")));
        } finally { h.disconnect(); }
    }
    static byte[] get(String path) throws Exception {
        boolean media=path.startsWith("/media/");
        String[] hosts=media?CDN:API;
        int start=media?cdn:api;
        Exception last=null;
        for(int i=0;i<hosts.length;i++){
            int idx=(start+i)%hosts.length;
            try {
                if(!media&&!ready) init(hosts[idx]);
                byte[] result=request(hosts[idx],path,media);
                if(media)cdn=idx;else api=idx;
                return result;
            }catch(Exception e){last=e;}
        }
        throw last;
    }
    private static synchronized void init(String host)throws Exception{
        if(ready)return;
        JSONObject settings=new JSONObject(new String(request(host,"/setting",false),UTF_8));
        String preferred=settings.optString("img_host");
        for(int i=0;i<CDN.length;i++)if(preferred.equals("https://"+CDN[i]))cdn=i;
        ready=true;
    }
    static int strips(int id,String file)throws Exception{
        if(id<220980||file.endsWith(".gif"))return 0;
        if(id<268850)return 10;
        String hash=digest(id+file.substring(0,file.lastIndexOf('.')));
        return 2+2*(hash.charAt(31)%(id<421926?10:8));
    }
}
