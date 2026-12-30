package org.reddybrowser.mobile;

import java.net.URI;
import java.util.Locale;
import java.util.regex.Pattern;

/** A URL can veto a capture, but cannot by itself authorise one. */
public final class PreviewPolicy {
    private static final Pattern UNSAFE = Pattern.compile(
        "log[-_]?in|sign[-_]?in|auth|password|passkey|verify|token|secret|account|bank|wallet|checkout|pay|billing|card|mail|inbox|profile|private|secure|session|identity|otp|reset|dashboard|patient|health|portal");
    public static boolean ordinary(String url) {
        if (!Navigation.allowed(url)) return false;
        URI u=URI.create(url);
        return u.getRawQuery()==null && u.getRawFragment()==null
            && !url.contains("%") && !UNSAFE.matcher(url.toLowerCase(Locale.ROOT)).find();
    }
    public static boolean eligible(boolean restricted, boolean committed, String url, String actual) {
        return !restricted && committed && ordinary(url) && url.equals(actual);
    }
    public static <T> boolean move(java.util.List<T> tabs,T from,T to) {
        int a=tabs.indexOf(from), b=tabs.indexOf(to);
        if (a<0 || b<0 || a==b) return false;
        tabs.add(b,tabs.remove(a));
        return true;
    }
}
