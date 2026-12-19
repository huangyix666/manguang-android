package app.manguang.reader;

import java.io.IOException;
import java.net.*;
import java.util.Locale;

// Website entries published by the project's JM_PUB_URL. Never follow an arbitrary Location.
final class VideoSite {
    static final String[] HOSTS={"comic18j-fufi.com","comic18j-bubu.com","comic18j-kiki.com",
        "18comic.vip","jmcomic-zzz.one","jmcomic-zzz.org"};

    static int index(String host){
        if(host==null)return -1;
        for(int i=0;i<HOSTS.length;i++)
            if(HOSTS[i].equalsIgnoreCase(host)||("www."+HOSTS[i]).equalsIgnoreCase(host))return i;
        return -1;
    }
    static boolean trusted(String address){
        try{
            URI u=new URI(address);
            return "https".equalsIgnoreCase(u.getScheme()) && index(u.getHost())>=0 &&
                u.getRawUserInfo()==null && (u.getPort()==-1||u.getPort()==443);
        }catch(Exception e){return false;}
    }
    static URL redirect(URL current,String location)throws IOException{
        if(location==null||location.contains("\\"))throw new IOException("REDIRECT");
        URL next=new URL(current,location);
        if(!trusted(next.toExternalForm())){
            String host=next.getHost().toLowerCase(Locale.ROOT);
            throw new IOException("REDIRECT"+(host.matches("[a-z0-9.-]{1,80}")?"@"+host:""));
        }
        String path=next.getPath();
        // Some mirrors redirect to the regional home page and drop the requested path.
        if(path.isEmpty()||path.equals("/"))return new URL(next,current.getFile());
        if(!path.matches("/((videos|movies|videos_cosav)(/.*)?|search/(videos|movies|videos_cosav)/?|(?:video|movie|video_cosav)/.+)"))
            throw new IOException("ROUTE");
        return next;
    }
}
