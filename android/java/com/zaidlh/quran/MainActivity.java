package com.zaidlh.quran;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebResourceRequest;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

/** القرآن الكريم: يحمّل واجهة الويب المضمّنة (assets/index.html) داخل WebView. */
public class MainActivity extends Activity {
    private static final String UPDATE_URL =
            "https://raw.githubusercontent.com/zapks-cloud/quran-app/main/update.json";
    private WebView web;
    private boolean dark = false;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        web = new WebView(this);
        web.setBackgroundColor(Color.parseColor("#F7F1E1"));
        setContentView(web);
        applyBars(false);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        web.addJavascriptInterface(new Bridge(), "QuranApp");
        web.setWebChromeClient(new WebChromeClient());
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if ("file".equals(u.getScheme())) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception e) { }
                return true;
            }
        });
        if (b == null) web.loadUrl("file:///android_asset/index.html");
        else web.restoreState(b);
        checkForUpdate();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        web.saveState(out);
    }

    /** يطابق ألوان شريط الحالة والتنقل مع الوضع الليلي/النهاري في الواجهة. */
    private void applyBars(boolean isDark) {
        dark = isDark;
        int bg = Color.parseColor(isDark ? "#14170F" : "#F7F1E1");
        int nav = Color.parseColor(isDark ? "#1C2015" : "#FFFAF0");
        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(nav);
        web.setBackgroundColor(bg);
        if (Build.VERSION.SDK_INT >= 23) {
            int f = getWindow().getDecorView().getSystemUiVisibility();
            f = isDark ? (f & ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR) : (f | View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
            if (Build.VERSION.SDK_INT >= 26)
                f = isDark ? (f & ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR) : (f | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
            getWindow().getDecorView().setSystemUiVisibility(f);
        }
    }

    private class Bridge {
        @JavascriptInterface
        public void setTheme(final boolean isDark) {
            runOnUiThread(new Runnable() { public void run() { applyBars(isDark); } });
        }
    }

    /** زر الرجوع: من صفحة السورة إلى القائمة، ومن القائمة إلى الخروج. */
    @Override
    public void onBackPressed() {
        web.evaluateJavascript(
                "(function(){if(location.hash.indexOf('#/surah')===0){location.hash='#/';return 1;}return 0;})()",
                new android.webkit.ValueCallback<String>() {
                    public void onReceiveValue(String v) {
                        if (!"1".equals(v)) MainActivity.super.onBackPressed();
                    }
                });
    }

    /** يقرأ update.json من المستودع، وإن وُجد إصدار أحدث يعرض نافذة تحديث. */
    private void checkForUpdate() {
        new Thread(new Runnable() {
            public void run() {
                try {
                    HttpURLConnection c = (HttpURLConnection) new URL(UPDATE_URL).openConnection();
                    c.setConnectTimeout(8000);
                    c.setReadTimeout(8000);
                    if (c.getResponseCode() != 200) return;
                    BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = r.readLine()) != null) sb.append(line);
                    r.close();
                    final JSONObject j = new JSONObject(sb.toString());
                    PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
                    long cur = Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode;
                    if (j.getLong("versionCode") > cur) {
                        runOnUiThread(new Runnable() { public void run() { showUpdate(j); } });
                    }
                } catch (Exception ignored) { }
            }
        }).start();
    }

    private void showUpdate(JSONObject j) {
        if (isFinishing()) return;
        final String url = j.optString("apkUrl");
        String msg = "الإصدار " + j.optString("versionName") + "\n" + j.optString("notes");
        AlertDialog d = new AlertDialog.Builder(this)
                .setTitle("تحديث جديد متاح")
                .setMessage(msg)
                .setPositiveButton("تحديث", new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface di, int w) {
                        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (Exception e) { }
                    }
                })
                .setNegativeButton("لاحقاً", null)
                .create();
        d.show();
    }
}
