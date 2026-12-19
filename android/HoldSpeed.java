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
    private boolean pending, holding, seeking;
    private boolean gesturesEnabled=true;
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

    void setGesturesEnabled(boolean enabled){
        if(!enabled)stop();
        gesturesEnabled=enabled;
    }

    private void claimGesture(){
        removeCallbacks(timer);
        pending=false;
        // Cancel the pending tap so a release does not pause playback.
        long now=android.os.SystemClock.uptimeMillis();
        MotionEvent cancel=MotionEvent.obtain(now,now,MotionEvent.ACTION_CANCEL,x,y,0);
        super.dispatchTouchEvent(cancel);
        cancel.recycle();
    }

    private void activate() {
        if(!pending || !isShown() || site.getAlpha()==0)return;
        claimGesture();
        holding=true;
        int token=++serial;
        site.evaluateJavascript("(()=>{const v=document.querySelector('video#vplayer_html5_api,video#vplayer,#vplayer video,video[data-mg-ready]');"+
                "if(!v||v.paused||v.ended)return false;"+
                "const rate=v.playbackRate;window.__mgRestoreRate=()=>{v.playbackRate=rate};"+
                "v.playbackRate=2;return true})()",result->{
            if(holding && serial==token && "true".equals(result)){
                hint.setText("  2×  快进中  ");
                hint.bringToFront();
                hint.setVisibility(View.VISIBLE);
            }
        });
    }

    void stop(){
        removeCallbacks(timer);
        pending=false;
        seeking=false;
        hint.setVisibility(View.GONE);
        if(!holding)return;
        serial++;
        holding=false;
        site.evaluateJavascript("if(typeof window.__mgRestoreRate==='function'){window.__mgRestoreRate();delete window.__mgRestoreRate}",null);
    }

    private int seconds(float dx){
        return Math.round(90f*dx/Math.max(1,getWidth()));
    }

    private void seek(int delta){
        if(delta==0)return;
        site.evaluateJavascript("((delta)=>{const v=document.querySelector('video#vplayer_html5_api,video#vplayer,#vplayer video,video[data-mg-ready]');"+
                "if(!v||!Number.isFinite(v.duration)||v.duration<=0)return;"+
                "v.currentTime=Math.max(0,Math.min(v.duration,v.currentTime+delta))})("+delta+")",null);
    }

    @Override public boolean dispatchTouchEvent(MotionEvent e){
        if(!gesturesEnabled)return super.dispatchTouchEvent(e);
        boolean consumed=holding||seeking;
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                stop();
                consumed=false;
                x=e.getX(); y=e.getY();
                float controls=64*getResources().getDisplayMetrics().density;
                if(site.getAlpha()>0&&y<getHeight()-controls){
                    pending=true;
                    postDelayed(timer,400);
                }
                break;
            case MotionEvent.ACTION_MOVE:
                float dx=e.getX()-x,dy=e.getY()-y;
                if(e.getY()<0||e.getY()>=getHeight()||e.getPointerCount()!=1){
                    stop();
                    break;
                }
                if(pending && Math.max(Math.abs(dx),Math.abs(dy))>slop){
                    if(Math.abs(dx)<=Math.abs(dy)*1.4f){
                        stop();
                        break;
                    }
                    claimGesture();
                    consumed=seeking=true;
                    hint.bringToFront();
                    hint.setVisibility(View.VISIBLE);
                }
                if(seeking){
                    int offset=seconds(dx);
                    hint.setText(offset==0?"取消跳转":(offset>0?"快进 ":"后退 ")+Math.abs(offset)+" 秒");
                }
                break;
            case MotionEvent.ACTION_UP:
                if(seeking)seek(seconds(e.getX()-x));
                stop();
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_OUTSIDE:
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
