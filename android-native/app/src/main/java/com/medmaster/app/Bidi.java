package com.medmaster.app;

/**
 * Arabic sentences that quote Latin words, scores, units or "1 / 2" counters get their
 * left-to-right runs reordered by the platform bidi algorithm. Wrapping each run in
 * isolate characters keeps it in reading order without changing the Arabic around it.
 */
final class Bidi {

    private static final char LRI = '\u2066';
    private static final char PDI = '\u2069';

    private Bidi() { }

    private static boolean inRun(char ch) {
        if ((ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z') || (ch >= '0' && ch <= '9')) return true;
        if (ch == '\u03bc' || ch == '\u00b5') return true; // the micro sign in /μL
        switch (ch) {
            case ' ': case '.': case ',': case ':': case ';': case '/': case '\\':
            case '%': case '-': case '\u2013': case '\u2014': case '+': case '\u00b0':
            case '\'': case '\u2019': case '(': case ')': case '[': case ']': case '_':
            case '<': case '>': case '=': case '*': case '\u00d7': case '\u00f7':
            case '\u2248': case '~': case '&':
                return true;
            default:
                return false;
        }
    }

    private static boolean hasArabic(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= '\u0600' && c <= '\u06ff') return true;
            if (c >= '\u0750' && c <= '\u077f') return true;
            if (c >= '\u08a0' && c <= '\u08ff') return true;
            if (c >= '\ufb50' && c <= '\ufdff') return true;
            if (c >= '\ufe70' && c <= '\ufeff') return true;
        }
        return false;
    }

    static String wrap(String text) {
        if (text == null || text.isEmpty() || !hasArabic(text)) return text;
        StringBuilder out = new StringBuilder(text.length() + 8);
        int i = 0;
        int n = text.length();
        while (i < n) {
            char ch = text.charAt(i);
            if (!inRun(ch) || ch == ' ') {
                out.append(ch);
                i++;
                continue;
            }
            int start = i;
            int end = i;
            boolean alnum = false;
            while (i < n) {
                char c = text.charAt(i);
                if (c == LRI || c == PDI) break;
                if (!inRun(c)) break;
                if (c != ' ') end = i + 1;
                if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')) alnum = true;
                i++;
            }
            if (end > start && alnum) {
                // a value and its unit must not split at a space or at the slash in mg/dL
                String run = text.substring(start, end).replace(" ", "\u00a0").replace("/", "\u2060/\u2060");
                out.append(LRI).append(run).append(PDI);
                if (end < i) out.append(text, end, i);
            } else {
                out.append(text, start, i);
            }
        }
        return out.toString();
    }
}
