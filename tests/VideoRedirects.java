package app.manguang.reader;
import java.io.IOException;
import java.net.URL;
class VideoRedirects {
 public static void main(String[] args)throws Exception {
  URL url=new URL("https://comic18j-bubu.com/videos/cartoon?page=2");
  for(String target:new String[]{"https://18comic.vip/","https://www.jmcomic-zzz.org/videos/cartoon?page=2","//comic18j-fufi.com/videos/cartoon?page=2"}){
   URL next=VideoSite.redirect(url,target);
   if(!next.getFile().equals(url.getFile())||!VideoSite.trusted(next.toString()))throw new AssertionError();
  }
  for(String target:new String[]{"http://18comic.vip/videos","https://18comic.vip.evil.test/videos","https://example.org@18comic.vip/videos","/ads","https://18comic.vip:444/videos"}){
   try{VideoSite.redirect(url,target);throw new AssertionError(target);}catch(IOException expected){}
  }
  System.out.println("Redirect cases passed");
 }
}
