package app.manguang.reader;

import java.net.*;
import java.io.*;
import java.util.*;
import java.util.function.Function;
import org.json.*;
import org.jsoup.Jsoup;
import org.jsoup.nodes.*;
import static java.nio.charset.StandardCharsets.UTF_8;

final class Video {
    static final String USER_AGENT="Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Mobile Safari/537.36";
    private static final String[] HOSTS=VideoSite.HOSTS;
    private static final String[] TYPES={"videos","videos_cosav","movies"};
    private static final String[] PREFIX={"/video/","/video_cosav/","/movie/"};
    private static volatile int preferred;
    // Keep first-party session cookies across regional redirects, without changing the system handler.
    private static final CookieManager session=new CookieManager(null,CookiePolicy.ACCEPT_ORIGINAL_SERVER);
    static volatile Function<String,String> browserCookies=address->null;
    static volatile String browserAgent=USER_AGENT;
    private static volatile android.content.SharedPreferences sitePreferences;
    private static final Map<String,String[]> entries=Collections.synchronizedMap(
        new LinkedHashMap<String,String[]>(1024,.75f,true){
            protected boolean removeEldestEntry(Map.Entry<String,String[]> e){return size()>2400;}
        });
    static String resolve(String key){
        if(key!=null && key.matches("section-[0-2]")){
            int type=key.charAt(8)-'0';
            return "https://"+HOSTS[preferred]+"/"+(type==0?"videos/cartoon":TYPES[type]);
        }
        String[] item=entries.get(key);
        return item==null?null:item[0];
    }
    static void configurePreferences(android.content.SharedPreferences preferences){
        sitePreferences=preferences;
        int saved=preferences==null?0:preferences.getInt("preferred-site",0);
        preferred=saved>=0&&saved<HOSTS.length?saved:0;
    }
    private static void setPreferred(int index){
        if(index<0||index>=HOSTS.length)return;
        preferred=index;
        android.content.SharedPreferences preferences=sitePreferences;
        if(preferences!=null)preferences.edit().putInt("preferred-site",index).apply();
    }
    static byte[] thumb(String key)throws Exception{
        String[] item=entries.get(key);
        if(item==null||item[1].isEmpty())throw new IOException();
        return download(item[1],true,0).bytes;
    }
    static String diagnosis(Throwable e){
        if(e instanceof UnknownHostException)return "DNS";
        if(e instanceof SocketTimeoutException)return "TIMEOUT";
        if(e instanceof javax.net.ssl.SSLException)return "TLS";
        if(e instanceof ConnectException||e instanceof NoRouteToHostException)return "CONNECT";
        if(e instanceof LinkageError)return "RUNTIME";
        String message=String.valueOf(e.getMessage());
        if(message.matches("HTTP [0-9]{3}"))return message.replace(" ","_");
        if(message.matches("REDIRECT(@[a-z0-9.-]+)?|ROUTE|LOOP|EXPIRED"))return message;
        if(message.equals("VERIFY"))return "VERIFY";
        if(message.equals("No list"))return "NO_LIST";
        if(e instanceof IOException)return "IO";
        return "PARSE";
    }
    static final class Failed extends IOException {
        final String codes;
        Failed(String codes){super("Video list failed");this.codes=codes;}
    }
    static void preferSite(String address){
        try{
            URL url=new URL(address);
            if(VideoSite.trusted(address)){
                int index=VideoSite.index(url.getHost());
                if(index>=0)setPreferred(index);
            }
        }catch(Exception ignored){}
    }
    static JSONObject openFavorite(int type,String id,String name,String poster,String path)throws Exception{
        if(type<0||type>=TYPES.length||id==null||!id.matches("[a-zA-Z0-9_-]{1,80}"))throw new IOException("EXPIRED");
        if(name==null)name=id;
        name=name.trim();
        if(name.isEmpty())name=id;
        if(name.length()>300)name=name.substring(0,300);
        if(poster==null||poster.length()>2048||!validPoster(poster))poster="";
        String key=UUID.randomUUID().toString();
        String base=PREFIX[type]+id;
        if(path==null||!path.startsWith(base+"/")||path.length()>1800||path.contains("..")||path.contains("?")||path.contains("#")||path.contains("\\"))path=base;
        String target="https://"+HOSTS[preferred]+path;
        if(!VideoSite.trusted(target))throw new IOException("EXPIRED");
        entries.put(key,new String[]{target,poster,Integer.toString(type),id,name});
        return new JSONObject().put("key",key).put("id",id).put("type",type).put("name",name)
            .put("poster",!poster.isEmpty()).put("posterUrl",poster).put("path",path);
    }
    static JSONObject detail(String key)throws Exception{
        String[] item=entries.get(key);
        if(item==null)throw new IOException("EXPIRED");
        Page page=download(item[0],false,0);
        int type=Integer.parseInt(item[2]);
        if(!page.url.getPath().startsWith(PREFIX[type]))throw new IOException("ROUTE");
        String origin="https://"+page.url.getAuthority();
        Document doc=Jsoup.parse(new String(page.bytes,UTF_8),page.url.toExternalForm());
        if(doc.selectFirst("#challenge-form, #challenge-running, #cf-challenge-running")!=null)
            throw new IOException("VERIFY");
        JSONObject result=VideoDetail.parse(doc,type,origin);
        entries.put(key,new String[]{page.url.toExternalForm(),item[1],item[2],item[3],item[4]});
        return result;
    }
    private static final class Page{
        final URL url;
        final byte[] bytes;
        Page(URL url,byte[] bytes){this.url=url;this.bytes=bytes;}
    }
    private static Page download(String address,boolean image,int redirects)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(address).openConnection();
        c.setInstanceFollowRedirects(false);
        c.setConnectTimeout(4000);
        c.setReadTimeout(10000);
        c.setRequestProperty("User-Agent",browserAgent);
        c.setRequestProperty("Referer","https://"+(image?HOSTS[preferred]:c.getURL().getHost())+"/");
        c.setRequestProperty("Accept-Encoding","identity");
        c.setRequestProperty("Accept","text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8");
        c.setRequestProperty("Accept-Language","zh-CN,zh;q=0.9,en-US;q=0.8");
        try{
            if(!image){
                LinkedHashMap<String,String> cookies=new LinkedHashMap<>();
                for(String header:session.get(c.getURL().toURI(),Collections.emptyMap()).getOrDefault("Cookie",Collections.emptyList()))
                    addCookies(cookies,header);
                addCookies(cookies,VideoSite.trusted(address)?browserCookies.apply(address):null);
                if(!cookies.isEmpty()){
                    StringJoiner header=new StringJoiner("; ");
                    for(Map.Entry<String,String> cookie:cookies.entrySet())header.add(cookie.getKey()+"="+cookie.getValue());
                    c.setRequestProperty("Cookie",header.toString());
                }
            }
            int status=c.getResponseCode();
            if(!image)session.put(c.getURL().toURI(),c.getHeaderFields());
            if(!image && (status==301||status==302||status==303||status==307||status==308)){
                if(redirects>=4)throw new IOException("LOOP");
                URL next=VideoSite.redirect(c.getURL(),c.getHeaderField("Location"));
                if(next.toString().equals(address)&&c.getHeaderField("Set-Cookie")==null)throw new IOException("LOOP");
                c.disconnect();
                return download(next.toExternalForm(),false,redirects+1);
            }
            if(!image && "challenge".equalsIgnoreCase(c.getHeaderField("cf-mitigated"))){
                preferSite(address);
                throw new IOException("VERIFY");
            }
            if(status!=200)throw new IOException("HTTP "+status);
            if(image&&!String.valueOf(c.getContentType()).startsWith("image/"))throw new IOException("Not an image");
            try(InputStream raw=c.getInputStream();
                InputStream in="gzip".equalsIgnoreCase(c.getContentEncoding())?new java.util.zip.GZIPInputStream(raw):raw){
                byte[] buf=new byte[8192];
                ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                for(int n;(n=in.read(buf))!=-1;){
                    if(bytes.size()+n>4194304)throw new IOException("Response too large");
                    bytes.write(buf,0,n);
                }
                return new Page(c.getURL(),bytes.toByteArray());
            }
        }finally{c.disconnect();}
    }
    private static void addCookies(Map<String,String> target,String header){
        if(header==null)return;
        for(String part:header.split(";")){
            String cookie=part.trim();
            int equals=cookie.indexOf('=');
            if(equals<=0)continue;
            String name=cookie.substring(0,equals).trim();
            if(name.matches("[!#$%&'*+.^_`|~0-9A-Za-z-]{1,128}"))target.put(name,cookie.substring(equals+1).trim());
        }
    }
    static byte[] list(int type,int page,String query)throws Exception{
        if(query==null)query="";
        if(type<0||type>=TYPES.length||page<1||page>10000||query.length()>100)throw new IOException();
        String route=query.isEmpty()?"/"+(type==0?"videos/cartoon":TYPES[type])+"?":
            "/search/"+TYPES[type]+"?search_query="+URLEncoder.encode(query,"UTF-8")+"&";
        int start=preferred;
        StringJoiner failures=new StringJoiner(",");
        for(int i=0;i<HOSTS.length;i++){
            int index=(start+i)%HOSTS.length;
            String origin="https://"+HOSTS[index];
            try{
                Page fetched=download(origin+route+"page="+page,false,0);
                origin="https://"+fetched.url.getAuthority();
                byte[] html=fetched.bytes;
                Document doc=Jsoup.parse(new String(html,UTF_8),origin);
                if(doc.selectFirst("form#challenge-form, #challenge-running, #cf-challenge-running")!=null){
                    preferSite(fetched.url.toString());
                    throw new IOException("VERIFY");
                }
                JSONObject result=parse(doc,type,page,origin);
                if(result.getJSONArray("items").length()==0 &&
                  (query.isEmpty()||doc.select("form[action=/search/"+TYPES[type]+"]").isEmpty()))
                    throw new IOException("No list");
                setPreferred(VideoSite.index(fetched.url.getHost()));
                return result.toString().getBytes(UTF_8);
            }catch(Exception e){
                String code=diagnosis(e);
                failures.add((index+1)+":"+code);
                if("VERIFY".equals(code))break;
                if("HTTP_403".equals(code)){setPreferred(index);break;}
            }
        }
        throw new Failed(failures.toString());
    }
    private static boolean validPoster(String url){
        if(url==null||!url.startsWith("https://"))return false;
        try{
            URI u=new URI(url);
            String host=u.getHost();
            if(host==null||u.getUserInfo()!=null||u.getPort()!=-1)return false;
            if(host.equals("apijm.cc")||host.equals("18api.cosav.club"))return true;
            if(!host.matches("cdn-msp[0-9]*[.].+"))return false;
            String domain=host.substring(host.indexOf('.')+1);
            return VideoSite.index(domain)>=0||domain.equals("jmdanjonproxy.vip")||domain.equals("jmdanjonproxy.xyz");
        }catch(URISyntaxException ignored){return false;}
    }
    private static String poster(Element img){
        for(String attr:new String[]{"data-original","data-src","src"}){
            String url=img.absUrl(attr);
            if(!url.contains("/blank.jpg")&&validPoster(url))return url;
        }
        return "";
    }
    static JSONObject parse(Document doc,int type,int page,String origin)throws Exception{
        JSONArray items=new JSONArray();
        Set<String> seen=new HashSet<>();
        for(Element link:doc.select("a[href^="+PREFIX[type]+"]")){
            String path=link.attr("href");
            if(path.contains("\\")||path.contains("..")||path.contains("?")||path.contains("#"))continue;
            Element img=link.selectFirst("img");
            if(img==null&&type==1&&link.parent()!=null)img=link.parent().selectFirst("img");
            if(img==null)continue;
            String name=img.attr("title").trim();
            if(name.isEmpty())name=img.attr("alt").trim();
            String id=path.substring(PREFIX[type].length()).split("/",2)[0];
            if(name.isEmpty()||!id.matches("[a-zA-Z0-9_-]+")||!seen.add(id))continue;
            String key=UUID.randomUUID().toString();
            String pic=poster(img);
            String target;
            try{target=origin+new URI(null,null,path,null).toASCIIString().replace("%25","%");}
            catch(URISyntaxException malformed){continue;}
            entries.put(key,new String[]{target,pic,Integer.toString(type),id,name});
            items.put(new JSONObject().put("key",key).put("id",id).put("type",type).put("name",name)
                .put("poster",!pic.isEmpty()).put("posterUrl",pic).put("path",target.substring(origin.length())));
        }
        boolean more=false;
        for(Element link:doc.select("a[href*=page=]")){
            if(link.attr("href").matches(".*[?&]page="+(page+1)+"([&#].*)?")){more=true;break;}
        }
        return new JSONObject().put("items",items).put("more",more);
    }
}


