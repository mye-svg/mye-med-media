package com.medmaster.app;

import android.net.Uri;
import android.os.Bundle;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import androidx.webkit.WebViewAssetLoader;

/** The isolated atlas viewer reads only its downloaded app-private files. */
public class AtlasViewActivity extends BaseActivity {
    public static final String TITLE = "title";
    public static final String ATLAS_ID = "atlas_id";
    private WebView web;
    /** the atlas pages may only load their own downloaded files and may not talk to any other origin */
    private static final String CSP =
            // 'wasm-unsafe-eval' is what the viewer's WebAssembly decoder needs; it is narrower than
            // 'unsafe-eval' because it allows WebAssembly only, never eval of a string
            "default-src 'self' data: blob:; script-src 'self' 'unsafe-inline' 'wasm-unsafe-eval' data: blob:; "
            + "style-src 'self' 'unsafe-inline'; img-src 'self' data: blob:; font-src 'self' data:; "
            + "connect-src 'self' data: blob:; frame-src 'none'; object-src 'none'; base-uri 'self'";

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        Theme.apply(this);
        setContentView(R.layout.activity_atlas);
        String id = getIntent().getStringExtra(ATLAS_ID);
        boolean layered = "layers".equals(id);
        AtlasStore.Atlas atlas = "atlas3d".equals(id) ? AtlasStore.ATLAS3D : AtlasStore.ATLAS;
        Ui.header(this, layered ? S.t(this, "الأطلس الطبقي", "Layered atlas") : atlas.title,
                S.t(this, "الطبقات الأساسية", "Core layers"), true);
        if (layered ? !LayerStore.ready(this) : !AtlasStore.ready(this, atlas)) { finish(); return; }
        java.io.File root = layered ? LayerStore.dir(this) : AtlasStore.dir(this, atlas);
        WebViewAssetLoader loader = new WebViewAssetLoader.Builder().addPathHandler("/offline/",
                new WebViewAssetLoader.InternalStoragePathHandler(this, root)).build();
        web = findViewById(R.id.web);
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        // the viewer never reads file:// or mixes http into the https asset origin
        settings.setAllowFileAccessFromFileURLs(false);
        settings.setAllowUniversalAccessFromFileURLs(false);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        // anything the viewer complains about lands in the log with its source, so a blank screen
        // can be traced to the exact file instead of guessed at
        web.setWebChromeClient(new android.webkit.WebChromeClient() {
            @Override public boolean onConsoleMessage(android.webkit.ConsoleMessage m) {
                android.util.Log.w("MYE_ERR", "viewer console: " + m.message()
                        + " @ " + m.sourceId() + ":" + m.lineNumber());
                return true;
            }
        });
        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                WebResourceResponse response = loader.shouldInterceptRequest(request.getUrl());
                if (response == null) {
                    // a missing file is a 404, not an empty 200: the viewer would try to parse nothing
                    android.util.Log.w("MYE_ERR", "viewer 404: " + request.getUrl());
                    return new WebResourceResponse("text/plain", "UTF-8", 404, "Not Found",
                            new java.util.HashMap<String, String>(), null);
                }
                String type = response.getMimeType();
                if (type != null && type.startsWith("text/html")) {
                    java.util.HashMap<String, String> headers = new java.util.HashMap<String, String>();
                    headers.put("Content-Security-Policy", CSP);
                    response.setResponseHeaders(headers);
                }
                return response;
            }
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri url = request.getUrl();
                return !"https".equals(url.getScheme()) || !"appassets.androidplatform.net".equals(url.getHost())
                        || url.getPath() == null || !url.getPath().startsWith("/offline/");
            }
        });
        web.loadUrl("https://appassets.androidplatform.net/offline/index.html" +
                (!layered && atlas == AtlasStore.ATLAS ? "?lite=1" : ""));
    }
    @Override protected void onDestroy() {
        if (web != null) { web.destroy(); web = null; }
        super.onDestroy();
    }
}
