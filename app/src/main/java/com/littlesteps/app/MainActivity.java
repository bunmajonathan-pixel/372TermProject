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
import android.view.View;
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
        // Keep content clear of the status and navigation bars (Android 15 draws edge-to-edge).
        web.setOnApplyWindowInsetsListener((v, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            }
            return insets;
        });
        setContentView(web);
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
