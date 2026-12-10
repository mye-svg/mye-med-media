package com.medmaster.app;

import android.os.Bundle;
import android.view.View;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.TextView;

/**
 * One isolated screen that shows a 3D atlas page. Nothing else in the app uses a WebView: this is
 * the only place, so it can be removed in one piece if a store ever objects to it.
 */
public class AtlasViewActivity extends BaseActivity {

    public static final String URL = "url";
    public static final String LOCAL_DIR = "dir";
    public static final String START = "start";
    public static final String TITLE = "title";

    private WebView web;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_atlas);
        String url = getIntent().getStringExtra(URL);
        String title = getIntent().getStringExtra(TITLE);
        Ui.header(this, title == null ? S.t(this, "الأطلس", "Atlas") : title, S.t(this, "بيحمّل…", "Loading…"), true);

        web = (WebView) findViewById(R.id.web);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        web.setWebViewClient(new WebViewClient() {
            @Override public void onPageFinished(WebView v, String u) {
                TextView sub = (TextView) findViewById(R.id.h_sub);
                if (sub != null) sub.setText(S.t(AtlasViewActivity.this, "اسحب بإصبعين للتقريب", "Pinch to zoom"));
            }
        });
        web.setWebChromeClient(new WebChromeClient());
        String dir = getIntent().getStringExtra(LOCAL_DIR);
        String start = getIntent().getStringExtra(START);
        if (dir != null) {
            String base = AtlasServer.start(new java.io.File(dir));
            if (base != null) web.loadUrl(base + (start == null ? "index.html" : start));
        } else if (url != null) {
            web.loadUrl(url);
        }
    }

    @Override public void onBackPressed() {
        if (web != null && web.canGoBack()) {
            web.goBack();
            return;
        }
        super.onBackPressed();
    }

    @Override protected void onDestroy() {
        if (web != null) {
            web.loadUrl("about:blank");
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }
}
