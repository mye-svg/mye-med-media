package com.medmaster.app;

/**
 * Every outside address the app points at, in one place. A blank value means the address is not
 * live yet: the screen says so plainly instead of pretending the feature exists.
 */
final class Links {

    static final String SITE = "https://mye-med.pages.dev";

    /** desktop installer */
    static final String WINDOWS = "";
    /** the website and the podcast */
    static final String PODCAST = "";
    /** recorded lesson videos */
    static final String LESSON_VIDEOS = "";
    /** sakeena videos */
    static final String SAKEENA = "";
    /** horror stories */
    static final String HORROR = "";
    /** prophets stories */
    static final String PROPHETS = "";
    /** the smart assistant */
    static final String ASSISTANT = "";
    /** the store listing */
    static final String STORE = "";

    private Links() { }

    static boolean live(String url) {
        return url != null && url.trim().length() > 0;
    }
}
