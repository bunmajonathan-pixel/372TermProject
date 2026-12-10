package com.littlesteps.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.graphics.Insets;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.FrameLayout;
import android.view.WindowInsets;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import com.littlesteps.core.api.ApiRouter;

/**
 * UI layer host. The screens (web/*.html|js|css, packaged as assets) run in a WebView and reach
 * the service layer through one JavaScript interface: LittleStepsNative.call(method, json).
 */
public class MainActivity extends Activity {
    private WebView web;
    private final Handler main = new Handler(Looper.getMainLooper());

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        web.setBackgroundColor(0xFFF4F1EC);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setTextZoom(100);
        web.setWebViewClient(new WebViewClient());
        web.setWebChromeClient(new WebChromeClient());
        web.addJavascriptInterface(new Bridge(), "LittleStepsNative");
        // Keep content clear of the status bar, navigation bar and keyboard. Android 15 always draws
        // edge-to-edge; on Android 11-14 we opt in too, so every version takes the same path and the
        // insets are applied exactly once. The padding goes on a plain container, because a WebView
        // does not lay its page out inside its own padding. Android 8-10 keep the classic layout.
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFFFFFFFF);
        root.addView(web, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            root.setOnApplyWindowInsetsListener((v, insets) -> {
                Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return WindowInsets.CONSUMED;
            });
        }
        setContentView(root);
        web.loadUrl("file:///android_asset/index.html");
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 7);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        new Thread(() -> ((LittleStepsApp) getApplication()).deliver()).start();
    }

    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() {
        web.evaluateJavascript("window.__lsBack ? window.__lsBack() : false", result -> {
            if (!"true".equals(result)) MainActivity.super.onBackPressed();
        });
    }

    /** Runs on the WebView's JavaBridge thread; the router is synchronized. */
    final class Bridge {
        @JavascriptInterface public String call(String method, String argsJson) {
            ApiRouter api = LittleStepsApp.router(MainActivity.this);
            String out = api.call(method, argsJson);
            main.post(() -> new Thread(() -> ((LittleStepsApp) getApplication()).deliver()).start());
            return out;
        }
    }

    @Override protected void onDestroy() {
        if (web != null) { web.removeJavascriptInterface("LittleStepsNative"); web.destroy(); }
        super.onDestroy();
    }
}
