package org.reddybrowser.mobile;

import java.util.*;

/** Local collection rules shared by the native panels and JVM checks. */
public final class LibraryData {
    private LibraryData() {}
    public static final int LIMIT = 100;

    public static String site(String url) {
        if (!Navigation.allowed(url)) return "";
        java.net.URI u = java.net.URI.create(url);
        int port = u.getPort();
        return "https://"+u.getHost().toLowerCase(Locale.ROOT)+(port<0 || port==443 ? "" : ":"+port);
    }

    public static boolean sameMeetingSite(String requesting, String visible, String selected) {
        String site = site(requesting);
        return !site.isEmpty() && site.equals(site(visible)) && site.equals(site(selected));
    }

    public static void forget(Collection<String> addresses, String origin) {
        if (!origin.isEmpty()) addresses.removeIf(url -> origin.equals(site(url)));
    }

    public static void visit(List<String> history, String url) {
        if (!Navigation.allowed(url)) return;
        history.remove(url);
        history.add(0,url);
        if (history.size()>LIMIT) history.remove(history.size()-1);
    }

    public static List<String> read(String raw) {
        List<String> result = new ArrayList<>();
        for (String url : raw.split("\n",LIMIT+1)) {
            if (Navigation.allowed(url) && !result.contains(url)) result.add(url);
            if (result.size()==LIMIT) break;
        }
        return result;
    }

    public static String name(String input) {
        if (input == null || input.matches("(?s).*[\\p{Cc}\\p{Cf}].*")) return "";
        String n = input.trim();
        return n.length()<=32 ? n : "";
    }

    public static Map<String,String> folders(Set<String> rows, Set<String> saved) {
        Map<String,String> result = new HashMap<>();
        for (String row : rows) {
            int split = row.indexOf('\t');
            if (split<1) continue;
            String folder = name(row.substring(0,split));
            String url = row.substring(split+1);
            if (!folder.isEmpty() && saved.contains(url) && Navigation.allowed(url))
                result.put(url,folder);
        }
        return result;
    }

    public static Set<String> encode(Map<String,String> folders) {
        Set<String> rows = new HashSet<>();
        for (Map.Entry<String,String> e : folders.entrySet())
            rows.add(e.getValue()+"\t"+e.getKey());
        return rows;
    }

    public static int progress(long bytes,long total) {
        if (total<=0 || bytes<0) return -1;
        return (int)Math.min(100,100.0*bytes/total);
    }
}
