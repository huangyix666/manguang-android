package app.manguang.reader;

import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.webkit.WebView;
import android.widget.FrameLayout;
import android.widget.TextView;

// Watch touches above the native transport controls, both inline and in Chrome custom views.
final class HoldSpeed extends FrameLayout {
    private final WebView site;
    private final TextView hint;
    private final float slop;
    private float x,y;
    private boolean pending, holding;
    private int serial;
    private final Runnable timer=this::activate;

    HoldSpeed(WebView site) {
        super(site.getContext());
        this.site=site;
        slop=ViewConfiguration.get(getContext()).getScaledTouchSlop()*2;
        hint=new TextView(getContext());
        hint.setText("  2×  快进中  ");
        hint.setTextColor(0xffffffff);
        hint.setPadding(12,8,12,8);
        hint.setBackgroundColor(0xc025252a);
        hint.setVisibility(View.GONE);
        LayoutParams params=new LayoutParams(-2,-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL);
        params.topMargin=(int)(12*getResources().getDisplayMetrics().density);
        addView(hint,params);
    }

    private void activate() {
        if(!pending || !isShown() || site.getAlpha()==0)return;
        pending=false;
        holding=true;
        int token=++serial;
        // Cancel the pending tap so a release does not pause playback.
        long now=android.os.SystemClock.uptimeMillis();
        MotionEvent cancel=MotionEvent.obtain(now,now,MotionEvent.ACTION_CANCEL,x,y,0);
        super.dispatchTouchEvent(cancel);
        cancel.recycle();
        site.evaluateJavascript("(()=>{const v=document.querySelector('video#vplayer_html5_api,video#vplayer,#vplayer video,video[data-mg-ready]');"+
                "if(!v||v.paused||v.ended)return false;"+
                "const rate=v.playbackRate;window.__mgRestoreRate=()=>{v.playbackRate=rate};"+
                "v.playbackRate=2;return true})()",result->{
            if(holding && serial==token && "true".equals(result)){
                hint.bringToFront();
                hint.setVisibility(View.VISIBLE);
            }
        });
    }

    void stop(){
        removeCallbacks(timer);
        pending=false;
        if(!holding)return;
        serial++;
        holding=false;
        hint.setVisibility(View.GONE);
        site.evaluateJavascript("if(typeof window.__mgRestoreRate==='function'){window.__mgRestoreRate();delete window.__mgRestoreRate}",null);
    }

    @Override public boolean dispatchTouchEvent(MotionEvent e){
        boolean consumed=holding;
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                stop();
                x=e.getX(); y=e.getY();
                float controls=64*getResources().getDisplayMetrics().density;
                if(site.getAlpha()>0&&y<getHeight()-controls){
                    pending=true;
                    postDelayed(timer,400);
                }
                break;
            case MotionEvent.ACTION_MOVE:
                if(Math.abs(e.getX()-x)>slop||Math.abs(e.getY()-y)>slop||
                   e.getX()<0||e.getX()>=getWidth()||e.getY()<0||e.getY()>=getHeight())stop();
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_OUTSIDE:
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                stop();
                break;
        }
        return consumed||super.dispatchTouchEvent(e);
    }

    @Override public void onWindowFocusChanged(boolean focused){
        if(!focused)stop();
        super.onWindowFocusChanged(focused);
    }
}
