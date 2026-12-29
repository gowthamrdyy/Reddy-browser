package org.reddybrowser.mobile;

import java.net.URI;
import java.net.URLEncoder;
import java.io.UnsupportedEncodingException;
import java.util.Locale;

/** All main-frame loads pass the same policy, including saved addresses. */
public final class Navigation {
    private Navigation() {}

    public static boolean allowed(String url) {
        if (url == null || url.length() > 8192 || url.indexOf('\\') >= 0) return false;
        try {
            URI u = URI.create(url);
            return "https".equalsIgnoreCase(u.getScheme()) && u.getHost() != null
                && u.getRawUserInfo() == null && u.getPort() != 0 && u.getPort() <= 65535;
        } catch (IllegalArgumentException invalid) {
            return false;
        }
    }

    public static String origin(String url) {
        return allowed(url) ? "https://" + URI.create(url).getRawAuthority().toLowerCase(Locale.ROOT) : "";
    }

    public enum Engine {
        DUCK("!d","DuckDuckGo","https://duckduckgo.com/?q="),
        GOOGLE("!g","Google","https://www.google.com/search?q="),
        BING("!b","Bing","https://www.bing.com/search?q="),
        BRAVE("!br","Brave","https://search.brave.com/search?q=");

        public final String shortcut, label;
        private final String prefix;
        Engine(String shortcut, String label, String prefix) { this.shortcut = shortcut; this.label = label; this.prefix = prefix; }

        public static Engine from(String key) {
            for (Engine engine : values()) if (engine.name().equals(key)) return engine;
            return DUCK;
        }
    }

    public static Engine shortcut(String value) {
        String lower = value.trim().toLowerCase(Locale.ROOT);
        for (Engine e : Engine.values())
            if (lower.equals(e.shortcut) || lower.startsWith(e.shortcut+" ")) return e;
        return null;
    }

    /** Match local paths only. Never surface query parameters or fragment tokens. */
    public static java.util.List<String> suggestions(String text, java.util.Set<String> saved,
                                                      java.util.List<String> recent) {
        String q = text.trim().toLowerCase(Locale.ROOT);
        java.util.List<String> result = new java.util.ArrayList<>();
        if (q.startsWith("https://")) q = q.substring(8);
        if (q.length()<2 || q.length()>2048 || q.startsWith("!")) return result;
        java.util.List<String> candidates = new java.util.ArrayList<>();
        for (String url : saved) if (url != null && url.toLowerCase(Locale.ROOT).contains(q)) candidates.add(url);
        java.util.Collections.sort(candidates);
        candidates.addAll(recent);
        java.util.List<String> partial = new java.util.ArrayList<>();
        for (String url : candidates) {
            if (url == null || url.contains("?") || url.contains("#") || !allowed(url)) continue;
            String path = url.substring(8).toLowerCase(Locale.ROOT);
            if (!path.contains(q)) continue;
            java.util.List<String> bucket = path.startsWith(q) ? result : partial;
            if (bucket.size()<5 && !bucket.contains(url)) bucket.add(url);
            if (result.size()==5) return result;
        }
        for (String url : partial) if (result.size()<5) result.add(url);
        return result;
    }

    public static String resolve(String input) {
        return resolve(input, Engine.DUCK);
    }

    public static String resolve(String input, Engine engine) {
        if (input == null) return null;
        String value = input.trim();
        if (value.isEmpty() || value.length() > 2048) return null;
        Engine once = shortcut(value);
        if (once != null) {
            value = value.substring(once.shortcut.length()).trim();
            return value.isEmpty() ? null : search(value,once);
        }
        String lower = value.toLowerCase(Locale.ROOT);
        if (lower.startsWith("https://") || lower.startsWith("http://")) {
            String upgraded = "https://" + value.substring(value.indexOf("://") + 3);
            return allowed(upgraded) ? upgraded : null;
        }
        String candidate = "https://" + value;
        if (allowed(candidate) && URI.create(candidate).getHost().contains(".")) return candidate;
        if (value.matches("(?is)^[a-z][a-z0-9+.-]*:.*") || value.contains("@")
            || value.contains("\\") || value.startsWith("/") || value.contains("://")) return null;
        return search(value,engine);
    }

    private static String search(String value, Engine engine) {
        try {
            String url = engine.prefix + URLEncoder.encode(value, "UTF-8");
            return allowed(url) ? url : null;
        } catch (UnsupportedEncodingException impossible) {
            throw new AssertionError(impossible);
        }
    }
}
