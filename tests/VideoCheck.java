package app.manguang.reader;
import org.json.*;
import java.util.*;
import static java.nio.charset.StandardCharsets.UTF_8;
class VideoCheck {
 public static void main(String[] args)throws Exception{
  boolean failed=false;for(int i=0;i<3;i++){
   try{
    JSONObject list=new JSONObject(new String(Video.list(i,1,""),UTF_8));
    JSONArray rows=list.getJSONArray("items");
    int covers=0;
    Set<String> ids=new HashSet<>();
    for(int j=0;j<rows.length();j++){
     JSONObject b=rows.getJSONObject(j);
     ids.add(b.getString("id"));
     if(b.getBoolean("poster"))covers++;
    }
    String key=rows.getJSONObject(0).getString("key");
    System.out.println(i+" count="+rows.length()+" covers="+covers+" more="+list.getBoolean("more")+" target="+Video.resolve(key).startsWith("https://"));
    org.jsoup.nodes.Document doc=org.jsoup.Jsoup.connect(Video.resolve(key)).userAgent("Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Mobile Safari/537.36").timeout(12000).get();
    System.out.println("video tags "+doc.select("video").size());
    try{System.out.println("thumb bytes "+Video.thumb(key).length);}catch(Exception e){System.out.println(e);}
    JSONArray next=new JSONObject(new String(Video.list(i,2,""),UTF_8)).getJSONArray("items");
    int fresh=0;
    for(int k=0;k<next.length();k++)if(ids.add(next.getJSONObject(k).getString("id")))fresh++;
    System.out.println("page 2 new "+fresh);
    String q=i==0?"720p":i==1?"制服":rows.getJSONObject(0).getString("name").substring(0,2);
    System.out.println("search "+new JSONObject(new String(Video.list(i,1,q),UTF_8)).getJSONArray("items").length());
   }catch(Exception e){System.out.println("failure "+e.getClass().getSimpleName());failed=true;}
  }
  if(failed)throw new AssertionError();
 }
}

