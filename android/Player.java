package app.manguang.reader;

import android.app.Activity;
import android.content.pm.ActivityInfo;
import android.graphics.Bitmap;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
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
    private final LinearLayout panel;
    private final WebView site;
    private final TextView title;
    private final Button retry;
    private final String entry;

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
    private final View.OnLayoutChangeListener layout;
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

    Player(Activity activity, FrameLayout root, WebView library, String entry, Runnable close, boolean verify) {
        this.activity = activity;
        this.root = root;
        this.entry = entry;
        this.verify=verify;
        previousOrientation=activity.getRequestedOrientation();
        filter=verify?"":filterCode(activity);

        panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundColor(0xff101116);
        LinearLayout bar = new LinearLayout(activity);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(button(verify?"完成验证":"‹ 返回", ()->{if(!exitFullscreen())close.run();}));
        title = new TextView(activity);
        title.setTextColor(0xffefeff3);
        title.setGravity(Gravity.CENTER);
        title.setTextSize(15);
        title.setText("正在打开…");
        bar.addView(title, new LinearLayout.LayoutParams(0,-2,1));
        rotate=button("横屏",()->setWide(!wide));
        if(!verify)bar.addView(rotate);
        bar.addView(button("刷新", this::reload));
        panel.addView(bar,-1,-2);
        site = new WebView(activity);
        inline=verify?null:new HoldSpeed(site);
        FrameLayout body=verify?new FrameLayout(activity):inline;
        panel.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        site.setOnTouchListener((v,event)->v.getAlpha()==0);
        site.setBackgroundColor(0xff101116);
        body.addView(site,-1,-1);
        retry = button("页面加载失败，点此重试",this::reload);
        retry.setVisibility(View.GONE);
        body.addView(retry,new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER));
        site.setAlpha(verify?1:0);
        root.addView(panel,-1,1);
        layout=(v,l,t,r,b,ol,ot,or,ob)->{
            int width=r-l-root.getPaddingLeft()-root.getPaddingRight();
            int height=b-t-root.getPaddingTop()-root.getPaddingBottom();
            int size=(verify||wide)?Math.max(1,height):Math.max(1,Math.min(height*2/3,width*9/16+(int)(48*activity.getResources().getDisplayMetrics().density)));
            if(panel.getLayoutParams().height==size)return;
            panel.setLayoutParams(new FrameLayout.LayoutParams(-1,size));
            FrameLayout.LayoutParams below=new FrameLayout.LayoutParams(-1,-1);
            below.topMargin=Math.min(size,Math.max(0,height-1));
            library.setLayoutParams(below);
        };
        root.addOnLayoutChangeListener(layout);
        layout.onLayoutChange(root,0,0,root.getWidth(),root.getHeight(),0,0,0,0);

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
                site.setAlpha(verify?1:0);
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
                if(verify)title.setText("原站验证");
                else reveal(generation,0);
            }

            @Override public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request.isForMainFrame()) showError();
            }

            @Override public void onReceivedHttpError(WebView view, WebResourceRequest request, WebResourceResponse response) {
                if(!verify && request.isForMainFrame() && (response.getStatusCode()==401 || response.getStatusCode()==403)){
                    showError();
                    retry.setText("站点拒绝访问，请点下方「检查原站」");
                    return;
                }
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
        if(!destroyed)layout.onLayoutChange(root,0,0,root.getWidth(),root.getHeight(),0,0,0,0);
    }

    private void reveal(int id,int attempt){
        if(destroyed || failed || id!=generation)return;
        site.evaluateJavascript(filter,result->{
            if(destroyed || failed || id!=generation)return;
            if("true".equals(result)){
                site.setAlpha(1);
                title.setText("长按 2×");
            }else if(attempt<18){
                site.postDelayed(()->reveal(id,attempt+1),400);
            }else{
                showError();
                retry.setText("未检测到播放器，可能需要验证 · 重试");
            }
        });
    }

    private Button button(String label, Runnable action) {
        Button button = new Button(activity);
        button.setBackgroundResource(android.R.drawable.list_selector_background);
        button.setTextColor(0xffff785f);
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setText(label);
        button.setOnClickListener(v -> action.run());
        return button;
    }

    private void reload() {
        if (destroyed) return;
        stopHold();
        retry.setVisibility(View.GONE);
        site.setAlpha(verify?1:0);
        site.setVisibility(View.VISIBLE);
        if (failed || site.getUrl() == null) site.loadUrl(entry);
        else site.reload();
        failed = false;
    }

    private void showError() {
        if (destroyed) return;
        failed = true;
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
        return true;
    }

    void pause() {
        stopHold();
        if(!verify)site.evaluateJavascript("document.querySelectorAll('video,audio').forEach(m=>m.pause())", null);
        site.onPause();
    }

    void resume() { site.onResume(); }

    void destroy() {
        stopHold();
        if(verify){
            Video.preferSite(site.getUrl());
            android.webkit.CookieManager.getInstance().flush();
        }
        destroyed = true;
        setWide(false);
        root.removeOnLayoutChangeListener(layout);
        exitFullscreen();
        site.stopLoading();
        site.onPause();
        site.setWebChromeClient(null);
        root.removeView(panel);
        ((FrameLayout) site.getParent()).removeView(site);
        site.destroy();
    }
}

