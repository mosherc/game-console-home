package com.oso.gameconsolehome;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

/**
 * The Internet Browser the PlayStation 3, Blades and Metro themes open: a WebView driven by an on-screen
 * pointer, as the PS3's browser is.
 * The arrows move the pointer (faster the longer they're held) and scroll at the edges, OK clicks,
 * Back goes back a page and then closes the browser.
 */
public class BrowserActivity extends Activity {
    private static final String HOME = "https://www.google.com/";
    private WebView web;
    private Pointer pointer;
    private float px, py;
    private long holdStart;
    private int heldKey;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        web.setWebViewClient(new WebViewClient());
        web.setWebChromeClient(new WebChromeClient());
        root.addView(web, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        pointer = new Pointer(this);
        root.addView(pointer, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);
        Uri data = getIntent().getData();
        web.loadUrl(data != null ? data.toString() : HOME);
        root.post(() -> {
            px = root.getWidth() / 2f;
            py = root.getHeight() / 2f;
            pointer.invalidate();
        });
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        boolean arrow = k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_DPAD_DOWN
                || k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT;
        boolean ok = k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_BUTTON_A;
        // while a text field has the keyboard, keys belong to it
        if (!arrow && !ok && k != KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(e);
        if (arrow) {
            if (e.getAction() == KeyEvent.ACTION_DOWN) {
                if (e.getRepeatCount() == 0 || heldKey != k) { holdStart = SystemClock.uptimeMillis(); heldKey = k; }
                float speed = 14 + Math.min(46, (SystemClock.uptimeMillis() - holdStart) / 18f);
                movePointer(k, speed);
            } else {
                heldKey = 0;
            }
            return true;
        }
        if (ok) {
            if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) click();
            return true;
        }
        if (e.getAction() == KeyEvent.ACTION_UP) {
            if (web.canGoBack()) web.goBack(); else finish();
        }
        return true;
    }

    private void movePointer(int k, float d) {
        int w = web.getWidth(), h = web.getHeight();
        float m = 4;
        switch (k) {
            case KeyEvent.KEYCODE_DPAD_UP:
                if (py <= m) web.scrollBy(0, -Math.round(d * 3)); else py = Math.max(m, py - d);
                break;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (py >= h - m) web.scrollBy(0, Math.round(d * 3)); else py = Math.min(h - m, py + d);
                break;
            case KeyEvent.KEYCODE_DPAD_LEFT:
                if (px <= m) web.scrollBy(-Math.round(d * 3), 0); else px = Math.max(m, px - d);
                break;
            default:
                if (px >= w - m) web.scrollBy(Math.round(d * 3), 0); else px = Math.min(w - m, px + d);
        }
        pointer.invalidate();
    }

    private void click() {
        long t = SystemClock.uptimeMillis();
        MotionEvent down = MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, px, py, 0);
        MotionEvent up = MotionEvent.obtain(t, t + 60, MotionEvent.ACTION_UP, px, py, 0);
        down.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN);
        up.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN);
        web.dispatchTouchEvent(down);
        web.dispatchTouchEvent(up);
        down.recycle();
        up.recycle();
    }

    @Override
    protected void onDestroy() {
        web.destroy();
        super.onDestroy();
    }

    /** The pointer: a white arrow with a dark edge. */
    private final class Pointer extends View {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), edge = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();

        Pointer(Context c) {
            super(c);
            fill.setColor(Color.WHITE);
            edge.setColor(0xCC000000);
            edge.setStyle(Paint.Style.STROKE);
            edge.setStrokeWidth(3);
        }

        @Override
        protected void onDraw(Canvas c) {
            float s = getHeight() / 1080f * 34;
            path.reset();
            path.moveTo(px, py);
            path.lineTo(px, py + s);
            path.lineTo(px + s * 0.27f, py + s * 0.74f);
            path.lineTo(px + s * 0.48f, py + s * 1.1f);
            path.lineTo(px + s * 0.62f, py + s * 1.03f);
            path.lineTo(px + s * 0.42f, py + s * 0.68f);
            path.lineTo(px + s * 0.75f, py + s * 0.68f);
            path.close();
            c.drawPath(path, edge);
            c.drawPath(path, fill);
        }
    }
}
