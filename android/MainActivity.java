package app.manguang.reader;

import android.app.Activity;
import android.graphics.Insets;
import android.os.Build;
import android.os.Bundle;
import android.view.WindowInsets;
import android.webkit.*;
import android.widget.FrameLayout;
import java.io.IOException;

public final class MainActivity extends Activity {
    private static final String ORIGIN = "https://appassets.androidplatform.net";
    private WebView web;
    private Player player;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Video.configurePreferences(getSharedPreferences("video-site", MODE_PRIVATE));
        CookieManager.getInstance().setAcceptCookie(true);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xff101116);
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            root.setOnApplyWindowInsetsListener((view, insets) -> {
                Insets safe = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
                return WindowInsets.CONSUMED;
            });
        }
        web = new WebView(this);
        web.setBackgroundColor(0xff101116);
        root.addView(web, -1, -1);
        setContentView(root);
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        Video.browserAgent=settings.getUserAgentString();
        Video.browserCookies=address->android.webkit.CookieManager.getInstance().getCookie(address);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        // All requests are answered locally below. Never return null to the network stack.
        settings.setCacheMode(WebSettings.LOAD_NO_CACHE);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
                String url = req.getUrl().toString();
                String prefix = ORIGIN + "/play/";
                String verifyPrefix = ORIGIN + "/verify/";
                String preflightPrefix = ORIGIN + "/preflight/";
                boolean sectionCheck = player==null && (url.startsWith(verifyPrefix)||url.startsWith(preflightPrefix))
                        && url.substring(url.lastIndexOf('/')+1).matches("section-[0-2]");
                if (req.isForMainFrame() && (req.hasGesture() || sectionCheck)
                        && (url.startsWith(prefix) || url.startsWith(verifyPrefix) || url.startsWith(preflightPrefix))) {
                    String key = req.getUrl().getLastPathSegment();
                    boolean silentVerify = url.startsWith(preflightPrefix);
                    boolean verify = silentVerify || url.startsWith(verifyPrefix);
                    String target = key == null ? null : Video.resolve(key);
                    boolean validKey = key!=null && ((verify && key.matches("section-[0-2]")) || key.matches("[0-9a-f-]{36}"));
                    if (!validKey || !VideoSite.trusted(target)) {
                        android.widget.Toast.makeText(MainActivity.this, "链接已失效，请刷新列表",
                                android.widget.Toast.LENGTH_SHORT).show();
                    } else {
                        if (player != null) player.destroy();
                        web.setVisibility(android.view.View.INVISIBLE);
                        player = new Player(MainActivity.this, root, web, key, target, MainActivity.this::closePlayer, verify, silentVerify);
                    }
                }
                return !url.equals(ORIGIN + "/index.html");
            }
            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest req) {
                android.net.Uri url = req.getUrl();
                String path = url.getPath();
                if (url.toString().startsWith(ORIGIN + "/") && path != null && !path.contains("..")) {
                    if (path.startsWith("/api/")) {
                        WebResourceResponse response = Online.response(url);
                        if (response != null) return response;
                        return new WebResourceResponse("text/plain", "UTF-8", 502, "Unavailable", null, null);
                    }
                    String ext = path.substring(path.lastIndexOf('.') + 1);
                    String mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
                    if ("js".equals(ext) || "mjs".equals(ext)) mime = "application/javascript";
                    if ("svg".equals(ext)) mime = "image/svg+xml";
                    try {
                        return new WebResourceResponse(mime, "UTF-8", getAssets().open(path.substring(1)));
                    } catch (IOException ignored) { }
                }
                return new WebResourceResponse("text/plain", "UTF-8", 404, "Not Found", null, null);
            }
        });
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0, this::navigateBack);
        }
        web.loadUrl(ORIGIN + "/index.html");
    }

    @Override public void onBackPressed() { navigateBack(); }

    private void navigateBack() {
        if (player != null) {
            if (!player.exitFullscreen()) closePlayer();
            return;
        }
        web.evaluateJavascript("typeof window.goBack === 'function' && window.goBack()", value -> {
            if (player == null && "false".equals(value)) finish();
        });
    }

    private void closePlayer() {
        if (player == null) return;
        Player previous = player;
        player = null;
        previous.destroy();
        web.setVisibility(android.view.View.VISIBLE);
        web.evaluateJavascript(previous.verifying()?"window.afterVerification()":"window.hideClip()",null);
        web.requestFocus();
    }

    @Override protected void onPause() {
        if (player != null) player.pause();
        CookieManager.getInstance().flush();
        super.onPause();
    }

    @Override protected void onResume() {
        super.onResume();
        if (player != null) player.resume();
    }

    @Override protected void onDestroy() {
        closePlayer();
        ((FrameLayout) web.getParent()).removeView(web);
        web.destroy();
        super.onDestroy();
    }
}
