package com.medmaster.app;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.DownloadListener;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** In-app browser for external links. http/https only. Back button goes back, then closes. */
public class BrowserActivity extends Activity {
    private WebView web;
    private TextView title;

    /** Returns true if the link was opened in the in-app browser, false if the caller should open it normally. */
    public static boolean open(Activity from, String url) {
        try {
            if (url == null) return false;
            Uri u = Uri.parse(url);
            String sc = u.getScheme();
            String host = u.getHost();
            if (sc == null || host == null) return false;
            sc = sc.toLowerCase();
            if (!(sc.equals("http") || sc.equals("https"))) return false;
            host = host.toLowerCase();
            String path = u.getPath() == null ? "" : u.getPath().toLowerCase();
            // Files and apps that should open outside: downloads, PDFs, store, chat and video apps
            if (path.endsWith(".apk") || path.endsWith(".exe") || path.endsWith(".pdf") || path.endsWith(".zip")
                    || path.endsWith(".mp4") || path.endsWith(".mp3") || path.endsWith(".json")) return false;
            if (host.equals("github.com") && path.contains("/releases/")) return false;
            if (host.equals("play.google.com") || host.equals("wa.me") || host.endsWith("whatsapp.com")
                    || host.equals("t.me") || host.endsWith("telegram.me") || host.equals("youtu.be")
                    || host.endsWith("youtube.com") || host.equals("maps.google.com") || host.equals("goo.gl")) return false;
            Intent i = new Intent(from, BrowserActivity.class);
            i.putExtra("u", url);
            from.startActivity(i);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private Button btn(String label, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(16);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(24, 0, 24, 0);
        b.setOnClickListener(l);
        return b;
    }

    @Override
    protected void onCreate(Bundle s) {
        super.onCreate(s);
        String url = getIntent() == null ? null : getIntent().getStringExtra("u");
        Uri u = url == null ? null : Uri.parse(url);
        String sc = u == null ? null : u.getScheme();
        if (sc == null || !(sc.equalsIgnoreCase("http") || sc.equalsIgnoreCase("https"))) {
            finish();
            return;
        }
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.WHITE);
        root.setFitsSystemWindows(true);
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(Color.parseColor("#E8F1EE"));
        bar.addView(btn("\u2715", new View.OnClickListener() { public void onClick(View v) { finish(); } }));
        bar.addView(btn("\u2190", new View.OnClickListener() { public void onClick(View v) { if (web.canGoBack()) web.goBack(); else finish(); } }));
        bar.addView(btn("\u2192", new View.OnClickListener() { public void onClick(View v) { if (web.canGoForward()) web.goForward(); } }));
        bar.addView(btn("\u21BB", new View.OnClickListener() { public void onClick(View v) { web.reload(); } }));
        title = new TextView(this);
        title.setSingleLine(true);
        title.setTextSize(12);
        title.setTextColor(Color.DKGRAY);
        title.setText(u.getHost());
        bar.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        bar.addView(btn("\u2197", new View.OnClickListener() {
            public void onClick(View v) {
                try {
                    String cur = web.getUrl();
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(cur == null ? "about:blank" : cur)));
                } catch (Throwable t) { }
            }
        }));
        root.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 132));
        web = new WebView(this);
        WebSettings ws = web.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setLoadWithOverviewMode(true);
        ws.setUseWideViewPort(true);
        ws.setSupportZoom(true);
        ws.setBuiltInZoomControls(true);
        ws.setDisplayZoomControls(false);
        ws.setAllowFileAccess(false);
        ws.setAllowContentAccess(false);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, String link) {
                try {
                    String l = link == null ? "" : link.toLowerCase();
                    if (l.startsWith("http://") || l.startsWith("https://")) return false;
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(link)));
                } catch (Throwable t) { }
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onReceivedTitle(WebView v, String t) {
                if (t != null && t.length() > 0) title.setText(t);
            }
        });
        web.setDownloadListener(new DownloadListener() {
            public void onDownloadStart(String link, String ua, String cd, String mime, long len) {
                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(link))); } catch (Throwable t) { }
            }
        });
        root.addView(web, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
        web.loadUrl(url);
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack(); else finish();
    }

    @Override
    protected void onDestroy() {
        try { if (web != null) { web.stopLoading(); web.destroy(); } } catch (Throwable t) { }
        super.onDestroy();
    }
}
