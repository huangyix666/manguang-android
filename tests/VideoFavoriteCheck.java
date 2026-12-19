package app.manguang.reader;
import org.json.*;
class VideoFavoriteCheck {
 public static void main(String[] args)throws Exception{
  Video.preferSite("https://18comic.vip/videos");
  JSONObject saved=Video.openFavorite(0,"12","test","https://other.invalid/a.jpg","/video/12/a%20b");
  if(saved.getBoolean("poster")||!Video.resolve(saved.getString("key")).equals("https://18comic.vip/video/12/a%20b"))throw new AssertionError();
  JSONObject other=Video.openFavorite(1,"12","test","","https://bad.invalid/");
  if(!Video.resolve(other.getString("key")).equals("https://18comic.vip/video_cosav/12"))throw new AssertionError();
  System.out.println("Favorite resolution passed");
 }
}
