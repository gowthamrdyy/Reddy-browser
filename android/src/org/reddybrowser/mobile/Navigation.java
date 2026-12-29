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
        DUCK("DuckDuckGo","https://duckduckgo.com/?q="),
        GOOGLE("Google","https://www.google.com/search?q="),
        BING("Bing","https://www.bing.com/search?q="),
        BRAVE("Brave","https://search.brave.com/search?q=");

        public final String label;
        private final String prefix;
        Engine(String label, String prefix) { this.label = label; this.prefix = prefix; }

        public static Engine from(String key) {
            for (Engine engine : values()) if (engine.name().equals(key)) return engine;
            return DUCK;
        }
    }

    public static String resolve(String input) {
        return resolve(input, Engine.DUCK);
    }

    public static String resolve(String input, Engine engine) {
        if (input == null) return null;
        String value = input.trim();
        if (value.isEmpty() || value.length() > 2048) return null;
        String lower = value.toLowerCase(Locale.ROOT);
        if (lower.startsWith("https://") || lower.startsWith("http://")) {
            String upgraded = "https://" + value.substring(value.indexOf("://") + 3);
            return allowed(upgraded) ? upgraded : null;
        }
        String candidate = "https://" + value;
        if (allowed(candidate) && URI.create(candidate).getHost().contains(".")) return candidate;
        if (value.matches("(?is)^[a-z][a-z0-9+.-]*:.*") || value.contains("@")
            || value.contains("\\") || value.startsWith("/") || value.contains("://")) return null;
        try {
            String url = engine.prefix + URLEncoder.encode(value, "UTF-8");
            return allowed(url) ? url : null;
        } catch (UnsupportedEncodingException impossible) {
            throw new AssertionError(impossible);
        }
    }
}
