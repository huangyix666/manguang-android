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
import android.widget.FrameLayout;
import android.widget.LinearLayout;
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
    private int portraitUi;
    private final Runnable hideBar=this::hideWideBar;

    private HoldSpeed fullscreen;
    private final HoldSpeed inline;
    private final boolean verify;
    private final int previousOrientation;
    private final Button rotate;
    private boolean wide;
    private WebChromeClient.CustomViewCallback callback;
    private int previousUi;
    private boolean destroyed, failed;
    private int generation;
    private final String filter;
    private static String filterCode(Activity context) {
        try(java.io.BufferedReader in=new java.io.BufferedReader(new java.io.InputStreamReader(context.getAssets().open("focus.js"),"UTF-8"))){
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

    Player(Activity activity, FrameLayout root, WebView library, String key, String entry, Runnable close, boolean verify) {
        this.activity = activity;
        this.root = root;
        this.entry = entry;
        this.key = key;
        this.library=library;
        this.verify=verify;
        previousOrientation=activity.getRequestedOrientation();
        filter=verify?"":filterCode(activity);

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
        bar.addView(button(verify?"返回重试":"‹ 返回", ()->{if(!exitFullscreen())close.run();}));
        title = new TextView(activity);
        title.setTextColor(0xffefeff3);
        title.setGravity(Gravity.CENTER);
        title.setTextSize(15);
        title.setSingleLine(true);
        title.setText("正在打开…");
        bar.addView(title, new LinearLayout.LayoutParams(0,-2,1));
        rotate=button("横屏",()->setWide(!wide));
        if(!verify)bar.addView(rotate);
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
        retry = button("页面加载失败，点此重试",this::reload);
        retry.setVisibility(View.GONE);
        body.addView(retry,new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER));
        root.addView(panel,-1,-1);

        WebSettings settings = site.getSettings();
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
                return request.isForMainFrame() ? (!permitted(url) || (!verify && request.hasGesture())) : !isHttps(url.toString());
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
                if (!permitted(Uri.parse(url))) {
                    view.stopLoading();
                    showError();
                    return;
                }
                title.setText("正在打开…");
            }

            @Override public void onPageFinished(WebView view, String url) {
                if(destroyed||failed||!permitted(Uri.parse(url)))return;
                if(verify)checkVerification(generation);
                else {
                    title.setText("视频");
                    if(wide){focusVideo(generation,0);scheduleHide();}
                }
            }

            @Override public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request.isForMainFrame()) showError();
            }

            @Override public void onReceivedHttpError(WebView view, WebResourceRequest request, WebResourceResponse response) {
                if (request.isForMainFrame() && (response.getStatusCode() >= 500 || response.getStatusCode() == 404)) showError();
            }
        });
        site.setWebChromeClient(new WebChromeClient() {
            @Override public void onShowCustomView(View view, CustomViewCallback done) {
                if (verify || destroyed || fullscreen != null) {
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

    private void checkVerification(int id){
        site.evaluateJavascript("Boolean(document.querySelector('#challenge-form,#challenge-running,#cf-challenge-running,iframe[src*=\"challenges.cloudflare.com\"]')||"+
                "/正在进行安全验证|正在進行安全驗證|just a moment|checking your browser/i.test(document.title+' '+(document.body?.innerText||'').slice(0,300)))",result->{
            if(destroyed || failed || generation!=id)return;
            title.setText("true".equals(result)?"等待原站验证":"检查原站");
        });
    }

    boolean verifying(){return verify;}
    private void stopHold(){
        if(inline!=null)inline.stop();
        if(fullscreen!=null)fullscreen.stop();
    }

    private void setWide(boolean enabled){
        if(wide==enabled || verify)return;
        stopHold();
        wide=enabled;
        rotate.setText(wide?"退出横屏":"横屏");
        activity.setRequestedOrientation(wide?ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE:previousOrientation);
        View decor=activity.getWindow().getDecorView();
        positionBody();
        showWideBar();
        if(enabled){
            portraitUi=decor.getSystemUiVisibility();
            focusVideo(generation,0);
            scheduleHide();
        }else{
            decor.setSystemUiVisibility(portraitUi);
            if(!destroyed)site.evaluateJavascript("window.__mgExitWide && window.__mgExitWide()",null);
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

    private void focusVideo(int id,int attempt){
        if(!wide || destroyed || failed || generation!=id)return;
        site.evaluateJavascript(filter,result->{
            if(wide && !destroyed && "true".equals(result) && bar.getAlpha()<1)
                site.evaluateJavascript("window.__mgControls && window.__mgControls(false)",null);
            if(wide && !destroyed && !"true".equals(result) && attempt<15)
                site.postDelayed(()->focusVideo(id,attempt+1),400);
        });
    }

    private void showWideBar(){
        bar.removeCallbacks(hideBar);
        bar.animate().cancel();
        if(wide && !destroyed && bar.getAlpha()<1)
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
        exitFullscreen();
        setWide(false);
        bar.removeCallbacks(hideBar);
        site.stopLoading();
        site.onPause();
        site.setWebChromeClient(null);
        root.removeView(panel);
        ((FrameLayout) site.getParent()).removeView(site);
        site.destroy();
    }
}

