package com.medmaster.app;

import android.net.Uri;
import android.webkit.WebSettings;

import java.util.HashMap;
import java.util.Map;

/**
 * One place for the rules the app applies to anything it opens: the viewer's WebView settings, the
 * CSP it serves with every page, which addresses it may navigate to, and what may be written to the
 * log. The proof screen reads these same values back, so what it reports is what the app uses.
 */
final class Hardening {

    /**
     * 'wasm-unsafe-eval' is what the viewer's WebAssembly decoder needs; it is narrower than
     * 'unsafe-eval' because it allows WebAssembly only, never eval of a string.
     */
    static final String CSP =
            "default-src 'self' data: blob:; script-src 'self' 'unsafe-inline' 'wasm-unsafe-eval' data: blob:; "
            + "style-src 'self' 'unsafe-inline'; img-src 'self' data: blob:; font-src 'self' data:; "
            + "connect-src 'self' data: blob:; frame-src 'none'; object-src 'none'; base-uri 'self'";

    static final String ASSET_ORIGIN = "https://appassets.androidplatform.net";
    static final String ASSET_ROOT = "/offline/";

    private Hardening() { }

    /** every flag the viewer needs, and nothing that lets a page reach the file system or the network */
    static void webSettings(WebSettings s) {
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setAllowFileAccessFromFileURLs(false);
        s.setAllowUniversalAccessFromFileURLs(false);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
    }

    /** headers served with every html response from the asset loader */
    static Map<String, String> cspHeaders() {
        Map<String, String> h = new HashMap<String, String>();
        h.put("Content-Security-Policy", CSP);
        return h;
    }

    /** the viewer may navigate only inside its own downloaded files, on the asset origin */
    static boolean navigable(Uri url) {
        return url != null
                && "https".equals(url.getScheme())
                && "appassets.androidplatform.net".equals(url.getHost())
                && url.getPath() != null
                && url.getPath().startsWith(ASSET_ROOT);
    }

    /**
     * A URL for the log without anything that could carry a secret: the query and fragment are cut
     * and the rest is trimmed. Nothing that logs an address may log it raw.
     */
    static String logSafe(String url) {
        if (url == null) return "";
        int cut = url.length();
        int q = url.indexOf('?');
        if (q >= 0 && q < cut) cut = q;
        int h = url.indexOf('#');
        if (h >= 0 && h < cut) cut = h;
        String p = url.substring(0, cut);
        return p.length() > 120 ? p.substring(0, 120) : p;
    }
}
