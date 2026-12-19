package app.manguang.reader;
import android.graphics.*;
import android.net.Uri;
import android.webkit.WebResourceResponse;
import java.io.*;
import java.util.concurrent.Semaphore;

final class Online {
    private static final Semaphore pages=new Semaphore(2,true);
    static WebResourceResponse response(Uri url, java.util.function.BiConsumer<String,org.json.JSONObject> onSources){
        try{
            String route=url.getPath().substring(5);
            String id=url.getQueryParameter("id");
            if(route.equals("videos")||route.equals("video-detail")){
                try{
                    if(route.equals("video-detail")){
                        org.json.JSONObject detail=Video.detail(id);
                        onSources.accept(id,(org.json.JSONObject)detail.remove("sources"));
                        return send("application/json",detail.toString().getBytes("UTF-8"));
                    }
                    return send("application/json",Video.list(Integer.parseInt(url.getQueryParameter("type")),
                        Integer.parseInt(url.getQueryParameter("page")),url.getQueryParameter("q")));
                }catch(Exception | LinkageError e){
                    if(route.equals("video-detail"))onSources.accept(id,null);
                    String codes=e instanceof Video.Failed?((Video.Failed)e).codes:Video.diagnosis(e);
                    byte[] data=new org.json.JSONObject().put("error",codes).toString().getBytes("UTF-8");
                    return send("application/json",data);
                }
            }
            if(route.equals("video-open")){
                try{
                    org.json.JSONObject opened=Video.openFavorite(Integer.parseInt(url.getQueryParameter("type")),
                        url.getQueryParameter("id"),url.getQueryParameter("name"),url.getQueryParameter("posterUrl"),url.getQueryParameter("path"));
                    return send("application/json",opened.toString().getBytes("UTF-8"));
                }catch(Exception e){
                    byte[] data=new org.json.JSONObject().put("error",Video.diagnosis(e)).toString().getBytes("UTF-8");
                    return send("application/json",data);
                }
            }
            if(route.equals("poster"))return send("image/jpeg",Video.thumb(id));
            if(route.equals("page")||route.equals("cover")){
                if(id==null||!id.matches("[0-9]{1,9}"))return null;
                if(route.equals("cover"))return send("image/jpeg",Source.get("/media/albums/"+id+".jpg"));
                String file=url.getQueryParameter("file");
                if(file==null||!file.matches("[a-zA-Z0-9_-]{1,80}\\.(webp|gif|jpg|jpeg|png)"))return null;
                pages.acquire();
                try{
                    byte[] raw=Source.get("/media/photos/"+id+"/"+file);
                    int count=Source.strips(Integer.parseInt(id),file);
                    if(count==0)return send("image/"+file.substring(file.lastIndexOf('.')+1).replace("jpg","jpeg"),raw);
                    BitmapFactory.Options opt=new BitmapFactory.Options();
                    opt.inJustDecodeBounds=true;
                    BitmapFactory.decodeByteArray(raw,0,raw.length,opt);
                    if(opt.outHeight<1||opt.outWidth<1||(long)opt.outHeight*opt.outWidth>16000000L) return null;
                    Bitmap input=BitmapFactory.decodeByteArray(raw,0,raw.length);
                    if(input==null)return null;
                    int w=input.getWidth(),h=input.getHeight(),step=h/count,extra=h%count;
                    Bitmap output=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
                    try{
                        Canvas canvas=new Canvas(output);
                        for(int i=0;i<count;i++){
                            int y=h-step*(i+1)-extra, dest=i==0?0:i*step+extra;
                            int size=step+(i==0?extra:0);
                            canvas.drawBitmap(input,new Rect(0,y,w,y+size),new Rect(0,dest,w,dest+size),null);
                        }
                        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                        output.compress(Bitmap.CompressFormat.JPEG,95,bytes);
                        return send("image/jpeg",bytes.toByteArray());
                    }finally{input.recycle();output.recycle();}
                }finally{pages.release();}
            }
            if(!route.matches("categories|categories/filter|latest|search|album|chapter|hot_tags|random_recommend"))return null;
            String query=url.getEncodedQuery();
            if(query!=null&&query.length()>2000)return null;
            return send("application/json",Source.get("/"+route+(query==null?"":"?"+query)));
        }catch(Exception e){return null;}
    }
    private static WebResourceResponse send(String mime,byte[] bytes){
        return new WebResourceResponse(mime,mime.startsWith("image/")?null:"UTF-8",new ByteArrayInputStream(bytes));
    }
}

