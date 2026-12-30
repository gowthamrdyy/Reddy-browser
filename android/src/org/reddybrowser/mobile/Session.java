package org.reddybrowser.mobile;

import java.util.ArrayList;
import java.util.List;

/** Only store addresses, never WebViews or form state. Empty lines are start pages. */
public final class Session {
    public static final int LIMIT = 12;
    public final List<String> urls = new ArrayList<>();
    public final List<String> groups = new ArrayList<>();
    public final List<Boolean> pinned = new ArrayList<>();
    public int selected;

    public static boolean reuseForReopen(int count, String url, boolean pinned, String group) {
        return count == 1 && url.isEmpty() && !pinned && group.isEmpty();
    }

    public static int compareTabs(boolean a,String first,boolean b,String second) {
        if (a!=b) return a ? -1 : 1;
        if (first.isEmpty()!=second.isEmpty()) return first.isEmpty() ? 1 : -1;
        return first.compareTo(second);
    }

    public static int neighbour(int current, int count, boolean forward) {
        if (count < 1 || current < 0 || current >= count) throw new IllegalArgumentException();
        return (current + count + (forward ? 1 : -1)) % count;
    }

    public static boolean matches(String title, String origin, String input) {
        String needle = input.trim().toLowerCase(java.util.Locale.ROOT);
        return title.toLowerCase(java.util.Locale.ROOT).contains(needle)
            || origin.toLowerCase(java.util.Locale.ROOT).contains(needle);
    }

    public static Session restore(boolean privateMode,boolean enabled,String data) {
        return privateMode || !enabled ? new Session() : read(data);
    }

    public static Session read(String data) {
        Session result = new Session();
        if (data == null || data.length() > LIMIT * 8228 + 2) return result;
        String[] lines = data.split("\n", LIMIT + 2);
        if (lines.length < 2 || lines.length > LIMIT + 1) return result;
        try { result.selected = Integer.parseInt(lines[0]); }
        catch (NumberFormatException e) { return new Session(); }
        if (result.selected < 0 || result.selected >= lines.length - 1) return new Session();
        for (int i = 1; i < lines.length; i++) {
            // Earlier snapshots contain plain URLs, including empty start pages.
            if (lines[i].indexOf('\t') < 0) {
                result.urls.add(Navigation.allowed(lines[i]) ? lines[i] : "");
                result.groups.add("");
                result.pinned.add(false);
                continue;
            }
            String[] parts = lines[i].split("\t",3);
            boolean tagged = parts.length==3 && ("0".equals(parts[0]) || "1".equals(parts[0]));
            String url = tagged ? parts[2] : lines[i];
            result.urls.add(Navigation.allowed(url) ? url : "");
            result.groups.add(tagged ? LibraryData.name(parts[1]) : "");
            result.pinned.add(tagged && "1".equals(parts[0]));
        }
        return result;
    }

    public static String write(List<String> urls,int selected) {
        return write(urls,selected,java.util.Collections.nCopies(urls.size(),""),
            java.util.Collections.nCopies(urls.size(),false));
    }

    public static String write(List<String> urls,int selected,List<String> groups,List<Boolean> pins) {
        if (urls.size()>LIMIT || selected<0 || selected>=urls.size() ||
                groups.size()!=urls.size() || pins.size()!=urls.size()) return "";
        StringBuilder out = new StringBuilder().append(selected);
        for (int i=0;i<urls.size();i++) {
            String group = LibraryData.name(groups.get(i));
            String url = urls.get(i);
            out.append('\n');
            if (pins.get(i) || !group.isEmpty()) out.append(pins.get(i) ? "1" : "0").append('\t').append(group).append('\t');
            if (Navigation.allowed(url)) out.append(url);
        }
        return out.toString();
    }
}
