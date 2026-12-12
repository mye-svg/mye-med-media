package com.medmaster.app;

/**
 * Every outside address the app points at, in one place. A blank value means the address is not
 * live yet: the screen says so plainly instead of pretending the feature exists.
 */
final class Links {

    static final String SITE = "https://mye-med.pages.dev";

    /** the desktop installer */
    static final String WINDOWS = "https://mye-med.pages.dev/exe/mye-med-windows-setup-9.0.83.exe";
    static final String WINDOWS_SIZE = "115 MB";

    /** lesson videos: part and lesson to video and PDF */
    static final String LESSON_VIDEOS = "https://mye-med.pages.dev/packs/lesson-videos.json";
    /** sakeena videos */
    static final String SAKEENA = "https://mye-med.pages.dev/data/sakina-videos.json";
    /** prophets stories */
    static final String PROPHETS = "https://mye-med.pages.dev/data/prophets.json";
    /** drama and horror series */
    static final String HORROR = "https://mye-med.pages.dev/drama/manifest.json";

    /** the site and its podcast: the podcast is not live, so the site is what opens */
    static final String PODCAST = SITE;
    /** the store listing is not live yet; the site page stands in */
    static final String STORE = "";
    /** the smart assistant */
    static final String ASSISTANT = "";

    private Links() { }

    static boolean live(String url) {
        return url != null && url.trim().length() > 0;
    }

    /**
     * Hosts the in-app player may stream from. Every media address in the published catalogs is on
     * the site; YouTube entries are opened in the browser instead, never in the player.
     */
    private static final String[] MEDIA_HOSTS = {"mye-med.pages.dev"};

    /**
     * The player takes a URL from an intent extra, and MainActivity is exported, so any app on the
     * phone could hand it file://, content:// or a host of its choosing. Only https on a media host
     * is allowed through; everything else is refused and logged.
     */
    static boolean media(String url) {
        if (url == null) return false;
        android.net.Uri uri = android.net.Uri.parse(url.trim());
        if (!"https".equals(uri.getScheme())) {
            android.util.Log.w("MYE_LINKS", "player refused a non-https address: scheme " + uri.getScheme());
            return false;
        }
        String host = uri.getHost();
        for (int i = 0; i < MEDIA_HOSTS.length; i++) {
            if (MEDIA_HOSTS[i].equals(host)) return true;
        }
        android.util.Log.w("MYE_LINKS", "player refused a host it does not stream from: " + host);
        return false;
    }
}
