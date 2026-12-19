package app.manguang.reader;

import android.app.Activity;
import android.content.pm.ActivityInfo;
import android.graphics.Bitmap;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.MotionEvent;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

final class Player {
    private final Activity activity;
    private final FrameLayout root;
    private final FrameLayout panel, body;
    private final LinearLayout bar;
    private final WebView site;
    private final TextView title;
    private final Button retry;
    private final String entry, key;
    private final Button favorite;
    private final WebView library;
    private final LinearLayout progressStatus;
    private final boolean silentVerify;
    private long verifyStartedAt;
    private int portraitUi;
    private final Runnable hideBar=this::hideWideBar;

    private HoldSpeed fullscreen;
    private final HoldSpeed inline;
    private final boolean verify;
    private final int previousOrientation;
    private final ImageButton rotate, expand;
    private boolean playing, landscape, checking;
    private final Runnable close;
    private final String stateScript, relatedScript;
    private final View.OnLayoutChangeListener resize=(v,l,t,r,b,ol,ot,or,ob)->layoutPlayer();
    private boolean wide;
    private WebChromeClient.CustomViewCallback callback;
    private int previousUi;
    private boolean destroyed, failed;
    private int generation;
    private final String filter;
    private static String script(Activity context,String name) {
        try(java.io.BufferedReader in=new java.io.BufferedReader(new java.io.InputStreamReader(context.getAssets().open(name),"UTF-8"))){
            StringBuilder result=new StringBuilder();
            for(String line;(line=in.readLine())!=null;)result.append(line).append((char)10);
            return result.toString();
        }catch(java.io.IOException ex){return "false";}
    }

    static boolean isHttps(String url) {
        if (url == null || url.contains("\\")) return false;
        Uri uri = Uri.parse(url);
        return "https".equals(uri.getScheme()) && uri.getHost() != null
                && !uri.getHost().isEmpty() && uri.getUserInfo() == null;
    }

    private boolean permitted(Uri url) {
        return VideoSite.trusted(url.toString());
    }

    Player(Activity activity, FrameLayout root, WebView library, String key, String entry, Runnable close, boolean verify, boolean silentVerify) {
        this.activity = activity;
        this.root = root;
        this.entry = entry;
        this.key = key;
        this.library=library;
        this.verify=verify;
        this.silentVerify=silentVerify;
        previousOrientation=activity.getRequestedOrientation();
        this.close=close;
        filter=verify?"":script(activity,"focus.js");
        stateScript=script(activity,"pageState.js");
        relatedScript=verify?"":script(activity,"recommendations.js");

        panel = new FrameLayout(activity){
            @Override public boolean dispatchTouchEvent(MotionEvent event){
                if(wide && !destroyed){
                    int action=event.getActionMasked();
                    if(action==MotionEvent.ACTION_DOWN){
                        // Dispatch before revealing the toolbar so a tap cannot hit a hidden button.
                        boolean handled=super.dispatchTouchEvent(event);
                        showWideBar();
                        if(!handled)scheduleHide();
                        return handled;
                    }
                    if(action==MotionEvent.ACTION_UP || action==MotionEvent.ACTION_CANCEL)scheduleHide();
                }
                return super.dispatchTouchEvent(event);
            }
        };
        panel.setBackgroundColor(0xff101116);
        bar = new LinearLayout(activity);
        bar.setBackgroundColor(0xe6101116);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(button(verify?"完成验证":"‹ 返回", ()->{if(!exitFullscreen())close.run();}));
        title = new TextView(activity);
        title.setTextColor(0xffefeff3);
        title.setGravity(Gravity.CENTER);
        title.setTextSize(15);
        title.setSingleLine(true);
        title.setText("正在打开…");
        bar.addView(title, new LinearLayout.LayoutParams(0,-2,1));
        rotate=iconButton("横屏","rotate_screen",this::toggleOrientation);
        expand=iconButton("全屏","expand_screen",()->setWide(!wide));
        bar.addView(expand);
        bar.addView(rotate);
        favorite=button("收藏",()->updateFavorite(true));
        if(!verify){
            bar.addView(favorite);
            updateFavorite(false);
        }
        bar.addView(button("刷新", this::reload));
        site = new WebView(activity);
        inline=verify?null:new HoldSpeed(site);
        body=verify?new FrameLayout(activity):inline;
        panel.addView(body,-1,-1);
        panel.addView(bar,-1,-2);
        bar.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->positionBody());
        site.setBackgroundColor(0xff101116);
        body.addView(site,-1,-1);
        if(silentVerify){
            progressStatus=new LinearLayout(activity);
            progressStatus.setOrientation(LinearLayout.VERTICAL);
            progressStatus.setGravity(Gravity.CENTER);
            progressStatus.setPadding(24,20,24,20);
            progressStatus.setBackgroundColor(0xff101116);
            TextView message=new TextView(activity);
            message.setText("正在安全连接原站…");
            message.setTextColor(0xffefeff3);
            message.setTextSize(16);
            progressStatus.addView(message,new LinearLayout.LayoutParams(-2,-2));
            ProgressBar progress=new ProgressBar(activity,null,android.R.attr.progressBarStyleHorizontal);
            progress.setIndeterminate(true);
            LinearLayout.LayoutParams progressParams=new LinearLayout.LayoutParams(
                    (int)(240*activity.getResources().getDisplayMetrics().density),-2);
            progressParams.topMargin=(int)(16*activity.getResources().getDisplayMetrics().density);
            progressStatus.addView(progress,progressParams);
            body.addView(progressStatus,new FrameLayout.LayoutParams(-1,-1));
        }else progressStatus=null;
        retry = button("页面加载失败，点此重试",this::reload);
        retry.setVisibility(View.GONE);
        body.addView(retry,new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER));
        root.addView(panel,-1,-1);
        root.addOnLayoutChangeListener(resize);
        setPlaying(false);
        // The verification WebView must remain visible while Cloudflare runs its
        // challenge. Its page may never reach onPageFinished during the check.
        site.setAlpha(verify&&!silentVerify?1:0);

        WebSettings settings = site.getSettings();
        // Cloudflare's verification widget is served from a separate origin.
        android.webkit.CookieManager.getInstance().setAcceptThirdPartyCookies(site,true);
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setMediaPlaybackRequiresUserGesture(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setSupportMultipleWindows(true);
        site.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri url = request.getUrl();
                return request.isForMainFrame() ? (!permitted(url) || (playing && request.hasGesture())) : !isHttps(url.toString());
            }

            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                Uri url = request.getUrl();
                if (request.isForMainFrame() ? permitted(url) : isHttps(url.toString())) return null;
                return new WebResourceResponse("text/plain", "UTF-8", 403, "Forbidden", null, null);
            }

            @Override public void onPageStarted(WebView view, String url, Bitmap icon) {
                if (destroyed) return;
                stopHold();
                generation++;
                checking=false;
                if(verify)verifyStartedAt=android.os.SystemClock.elapsedRealtime();
                if(playing)setPlaying(false);
                site.setAlpha(verify&&!silentVerify?1:0);
                if (!permitted(Uri.parse(url))) {
                    view.stopLoading();
                    showError();
                    return;
                }
                title.setText(silentVerify?"正在连接原站…":"正在打开…");
                int id=generation;
                site.postDelayed(()->{
                    if(id==generation&&!destroyed&&!failed&&!playing&&!checking
                            &&(silentVerify||view.getProgress()>=50)){
                        checking=true;
                        inspect(id,0);
                    }
                },2000);
            }

            @Override public void onPageFinished(WebView view, String url) {
                if(destroyed||failed||!permitted(Uri.parse(url))||!url.equals(view.getUrl()))return;
                if(verify){
                    if(silentVerify){
                        if(!checking){checking=true;inspect(generation,0);}
                    }else title.setText("原站验证");
                    return;
                }
                if(!checking && !playing){
                    checking=true;
                    inspect(generation,0);
                }
            }

            @Override public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request.isForMainFrame()) showError();
            }

            @Override public void onReceivedHttpError(WebView view, WebResourceRequest request, WebResourceResponse response) {
                if(!request.isForMainFrame())return;
                int status=response.getStatusCode();
                if(status==404 || (status>=500 && status!=503))showError();
            }
        });
        site.setWebChromeClient(new WebChromeClient() {
            @Override public void onShowCustomView(View view, CustomViewCallback done) {
                if (!playing || destroyed || fullscreen != null) {
                    done.onCustomViewHidden();
                    return;
                }
                stopHold();
                fullscreen = new HoldSpeed(site);
                fullscreen.addView(view,-1,-1);
                callback = done;
                View decor = activity.getWindow().getDecorView();
                previousUi = decor.getSystemUiVisibility();
                decor.setSystemUiVisibility(previousUi | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
                view.setBackgroundColor(0xff000000);
                root.addView(fullscreen,-1,-1);
            }

            @Override public void onHideCustomView() { if(fullscreen!=null)exitFullscreen(); }
        });
        site.loadUrl(entry);
    }

    private void updateFavorite(boolean change){
        favorite.setEnabled(false);
        library.evaluateJavascript("window.playerFavorite('"+key+"',"+change+")",value->{
            if(destroyed)return;
            favorite.setText("true".equals(value)?"已收藏":"收藏");
            favorite.setEnabled("true".equals(value)||"false".equals(value));
        });
    }

    private ImageButton iconButton(String label,String drawable,Runnable action){
        ImageButton b=new ImageButton(activity);
        int size=(int)(44*activity.getResources().getDisplayMetrics().density);
        b.setLayoutParams(new LinearLayout.LayoutParams(size,size));
        b.setBackgroundResource(android.R.drawable.list_selector_background);
        b.setContentDescription(label);
        b.setImageResource(activity.getResources().getIdentifier(drawable,"drawable",activity.getPackageName()));
        b.setOnClickListener(v->action.run());
        return b;
    }

    private void layoutPlayer(){
        if(destroyed)return;
        int width=root.getWidth()-root.getPaddingLeft()-root.getPaddingRight();
        int height=root.getHeight()-root.getPaddingTop()-root.getPaddingBottom();
        boolean split=playing&&!wide;
        int size=split?Math.min(height*2/3,Math.max(1,width*9/16+bar.getHeight())):-1;
        if(panel.getLayoutParams().height!=size)
            panel.setLayoutParams(new FrameLayout.LayoutParams(-1,size));
        library.setVisibility(split?View.VISIBLE:View.INVISIBLE);
        FrameLayout.LayoutParams params=(FrameLayout.LayoutParams)library.getLayoutParams();
        int top=split?size:0;
        if(params.topMargin!=top){params.topMargin=top;library.setLayoutParams(params);}
    }

    private void setPlaying(boolean ready){
        if(!ready && wide)setWide(false);
        playing=ready;
        if(inline!=null)inline.setGesturesEnabled(ready);
        for(View v:new View[]{favorite,rotate,expand})v.setVisibility(ready?View.VISIBLE:View.GONE);
        layoutPlayer();
    }

    private void inspect(int id,int attempt){
        if(destroyed||failed||generation!=id||playing)return;
        site.evaluateJavascript(stateScript,result->{
            if(destroyed||failed||generation!=id||playing)return;
            String address=site.getUrl();
            if(!VideoSite.trusted(address)){checking=false;return;}
            if(verify && ("\""+key+"\"").equals(result)){
                android.webkit.CookieManager.getInstance().flush();
                close.run();
                return;
            }
            if(!verify && "\"player\"".equals(result) && sameVideo(address) && site.getProgress()>=80){
                site.evaluateJavascript(filter,ok->{
                    if(destroyed||failed||generation!=id)return;
                    if(!"true".equals(ok)){waitForPage(id,attempt,true);return;}
                    site.setAlpha(1);
                    title.setText("视频");
                    setPlaying(true);
                    site.evaluateJavascript(relatedScript,rows->{
                        if(destroyed||failed||generation!=id)return;
                        // Treat page values strictly as data when crossing to the local library.
                        String data=org.json.JSONObject.quote(rows!=null&&rows.startsWith("[")?rows:"[]");
                        library.evaluateJavascript("window.showClip('"+key+"',JSON.parse("+data+"))",null);
                    });
                });
                return;
            }
            waitForPage(id,attempt,"\"verify\"".equals(result));
        });
    }

    private boolean sameVideo(String address){
        java.util.List<String> a=Uri.parse(address).getPathSegments(),b=Uri.parse(entry).getPathSegments();
        return a.size()>=2 && b.size()>=2 && a.get(0).equals(b.get(0)) && a.get(1).equals(b.get(1));
    }

    private void waitForPage(int id,int attempt,boolean gate){
        boolean showChallenge=silentVerify && android.os.SystemClock.elapsedRealtime()-verifyStartedAt>=12000;
        if(showChallenge){
            site.setAlpha(1);
            if(progressStatus!=null)progressStatus.setVisibility(View.GONE);
            title.setText(gate?"请完成原站验证":"原站暂未通过验证");
        }
        if(gate || attempt>=4){
            if(!silentVerify || showChallenge){
                site.setAlpha(1);
                if(progressStatus!=null)progressStatus.setVisibility(View.GONE);
                if(!showChallenge)title.setText(gate?"原站验证":"检查原站");
            }
        }
        site.postDelayed(()->inspect(id,attempt+1),attempt<6?450:1200);
    }

    boolean verifying(){return verify;}
    private void stopHold(){
        if(inline!=null)inline.stop();
        if(fullscreen!=null)fullscreen.stop();
    }

    private void toggleOrientation(){
        if(!wide)setWide(true);
        landscape=!landscape;
        rotate.setContentDescription(landscape?"竖屏":"横屏");
        activity.setRequestedOrientation(landscape?ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE:previousOrientation);
    }

    private void setWide(boolean enabled){
        if(wide==enabled || verify)return;
        stopHold();
        wide=enabled;
        expand.setContentDescription(wide?"退出全屏":"全屏");
        expand.setImageResource(activity.getResources().getIdentifier(wide?"collapse_screen":"expand_screen","drawable",activity.getPackageName()));
        if(!wide && landscape){
            landscape=false;
            rotate.setContentDescription("横屏");
            activity.setRequestedOrientation(previousOrientation);
        }
        layoutPlayer();
        View decor=activity.getWindow().getDecorView();
        positionBody();
        showWideBar();
        if(enabled){
            portraitUi=decor.getSystemUiVisibility();
            scheduleHide();
        }else{
            decor.setSystemUiVisibility(portraitUi);
        }
    }

    private void positionBody(){
        FrameLayout.LayoutParams params=(FrameLayout.LayoutParams)body.getLayoutParams();
        int top=wide?0:bar.getHeight();
        if(params.topMargin!=top){
            params.topMargin=top;
            body.setLayoutParams(params);
        }
    }

    private void showWideBar(){
        bar.removeCallbacks(hideBar);
        bar.animate().cancel();
        if(playing && !destroyed && bar.getAlpha()<1)
            site.evaluateJavascript("window.__mgControls && window.__mgControls(true)",null);
        bar.setAlpha(1);
        bar.setVisibility(View.VISIBLE);
    }

    private void scheduleHide(){
        bar.removeCallbacks(hideBar);
        if(wide && !destroyed && fullscreen==null)bar.postDelayed(hideBar,3000);
    }

    private void hideWideBar(){
        if(!wide || destroyed || fullscreen!=null || failed)return;
        activity.getWindow().getDecorView().setSystemUiVisibility(portraitUi | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        site.evaluateJavascript("window.__mgControls && window.__mgControls(false)",null);
        bar.animate().alpha(0).setDuration(200).withEndAction(()->bar.setVisibility(View.INVISIBLE)).start();
    }

    private Button button(String label, Runnable action) {
        Button button = new Button(activity);
        button.setBackgroundResource(android.R.drawable.list_selector_background);
        button.setTextColor(0xffff785f);
        button.setMinWidth(0);
        int padding=(int)(9*activity.getResources().getDisplayMetrics().density);
        button.setPadding(padding,0,padding,0);
        button.setMinimumWidth(0);
        button.setText(label);
        button.setOnClickListener(v -> action.run());
        return button;
    }

    private void reload() {
        if (destroyed) return;
        stopHold();
        generation++;
        retry.setVisibility(View.GONE);
        site.setVisibility(View.VISIBLE);
        if (failed || site.getUrl() == null) site.loadUrl(entry);
        else site.reload();
        failed = false;
        scheduleHide();
    }

    private void showError() {
        if (destroyed) return;
        failed = true;
        setPlaying(false);
        if(progressStatus!=null)progressStatus.setVisibility(View.GONE);
        showWideBar();
        retry.setText("页面加载失败，点此重试");
        exitFullscreen();
        title.setText("加载失败");
        site.setVisibility(View.INVISIBLE);
        retry.setVisibility(View.VISIBLE);
    }

    boolean exitFullscreen() {
        if (fullscreen == null) {
            if(!wide)return false;
            setWide(false);
            return true;
        }
        stopHold();
        WebChromeClient.CustomViewCallback done = callback;
        root.removeView(fullscreen);
        fullscreen.removeAllViews();
        fullscreen = null;
        callback = null;
        activity.getWindow().getDecorView().setSystemUiVisibility(previousUi);
        done.onCustomViewHidden();
        if(wide){showWideBar();scheduleHide();}
        return true;
    }

    void pause() {
        stopHold();
        bar.removeCallbacks(hideBar);
        if(!verify)site.evaluateJavascript("document.querySelectorAll('video,audio').forEach(m=>m.pause())", null);
        site.onPause();
    }

    void resume() { site.onResume(); scheduleHide(); }

    void destroy() {
        stopHold();
        if(verify){
            Video.preferSite(site.getUrl());
            android.webkit.CookieManager.getInstance().flush();
        }
        destroyed = true;
        root.removeOnLayoutChangeListener(resize);
        exitFullscreen();
        setWide(false);
        library.setVisibility(View.VISIBLE);
        FrameLayout.LayoutParams libraryParams=(FrameLayout.LayoutParams)library.getLayoutParams();
        if(libraryParams.topMargin!=0){
            libraryParams.topMargin=0;
            library.setLayoutParams(libraryParams);
        }
        bar.removeCallbacks(hideBar);
        site.stopLoading();
        site.onPause();
        site.setWebChromeClient(null);
        root.removeView(panel);
        ((FrameLayout) site.getParent()).removeView(site);
        site.destroy();
    }
}

