package org.reddybrowser.mobile;

import java.util.ArrayList;
import java.util.List;

/** Only store addresses, never WebViews or form state. Empty lines are start pages. */
public final class Session {
    public static final int LIMIT = 12;
    public final List<String> urls = new ArrayList<>();
    public int selected;

    public static int neighbour(int current, int count, boolean forward) {
        if (count < 1 || current < 0 || current >= count) throw new IllegalArgumentException();
        return (current + count + (forward ? 1 : -1)) % count;
    }

    public static boolean matches(String title, String origin, String input) {
        String needle = input.trim().toLowerCase(java.util.Locale.ROOT);
        return title.toLowerCase(java.util.Locale.ROOT).contains(needle)
            || origin.toLowerCase(java.util.Locale.ROOT).contains(needle);
    }

    public static Session read(String data) {
        Session result = new Session();
        if (data == null || data.length() > LIMIT * 8193 + 2) return result;
        String[] lines = data.split("\n", LIMIT + 2);
        if (lines.length < 2 || lines.length > LIMIT + 1) return result;
        try { result.selected = Integer.parseInt(lines[0]); }
        catch (NumberFormatException e) { return new Session(); }
        if (result.selected < 0 || result.selected >= lines.length - 1) return new Session();
        for (int i = 1; i < lines.length; i++)
            result.urls.add(Navigation.allowed(lines[i]) ? lines[i] : "");
        return result;
    }

    public static String write(List<String> urls, int selected) {
        if (urls.size() > LIMIT || selected < 0 || selected >= urls.size()) return "";
        StringBuilder out = new StringBuilder().append(selected);
        for (String url : urls) out.append('\n').append(Navigation.allowed(url) ? url : "");
        return out.toString();
    }
}
