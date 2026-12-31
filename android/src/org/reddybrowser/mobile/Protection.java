package org.reddybrowser.mobile;

import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/** Immutable packaged rules. Request callbacks run off the UI thread. */
public final class Protection {
    public enum Kind { AD, TRACKER }
    private final Map<String,Kind> rules;
    private static Map<String,Kind> packaged;
    // Only the validated packaged list is reusable. Decisions and counters belong to a window.
    public static synchronized Protection bundled(java.util.function.Supplier<InputStream> open) {
        if(packaged==null) packaged=Collections.unmodifiableMap(new Protection(open.get()).rules);
        return new Protection(packaged);
    }
    private Protection(Map<String,Kind> packaged){rules=packaged;}
    private final Set<String> paused = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final Map<String,Boolean> adChoices = new ConcurrentHashMap<>();
    public final AtomicLong ads = new AtomicLong();
    public final AtomicLong trackers = new AtomicLong();

    private static final java.util.regex.Pattern RULE = java.util.regex.Pattern.compile("(ad|tracker) [a-z0-9-]+(\\.[a-z0-9-]+)+");
    public Protection(InputStream source) {
        rules=new HashMap<>(6144);
        java.util.regex.Matcher matcher=RULE.matcher("");
        try (BufferedReader input = new BufferedReader(new InputStreamReader(source,StandardCharsets.US_ASCII))) {
            String row;
            while ((row=input.readLine())!=null) {
                if (!matcher.reset(row).matches())
                    throw new IllegalArgumentException("Malformed protection rule");
                int split = row.indexOf(' ');
                if (rules.put(row.substring(split+1),split==2 ? Kind.AD : Kind.TRACKER)!=null)
                    throw new IllegalArgumentException("Duplicate protection rule");
            }
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read protection rules",e);
        }
        if (rules.isEmpty()) throw new IllegalArgumentException("Empty protection rules");
    }

    public static String host(String url) {
        if (url==null) return "";
        try {
            return host(URI.create(url));
        } catch (IllegalArgumentException e) { return ""; }
    }
    private static String host(URI u) {
        if (!"https".equalsIgnoreCase(u.getScheme()) && !"http".equalsIgnoreCase(u.getScheme())) return "";
        String name = u.getHost();
        if (name==null) return "";
        name = name.toLowerCase(Locale.ROOT);
        return name.endsWith(".") ? name.substring(0,name.length()-1) : name;
    }
    public void setAds(String site,boolean on) {
        if (!site.isEmpty()) adChoices.put(site,on);
    }
    public boolean adsEnabled(String site) {
        return !paused(site) && adChoices.getOrDefault(site,enabled(ADS));
    }
    public boolean cosmeticsEnabled(String site) {
        return !paused(site) && adChoices.getOrDefault(site,enabled(COSMETIC));
    }

    public static final int ADS=1, TRACKERS=2, COSMETIC=4, STRICT=8;
    public static final int STANDARD=ADS|TRACKERS|COSMETIC, ALL=STANDARD|STRICT;
    public volatile int options=STANDARD;
    public boolean enabled(int flag) { return (options & flag)!=0; }

    public int size() { return rules.size(); }
    public boolean paused(String site) { return paused.contains(site); }
    public void setPaused(String site,boolean value) {
        if (site.isEmpty()) return;
        if (value) paused.add(site);
        else paused.remove(site);
    }

    public Kind match(String target) {
        String candidate = target;
        while (!candidate.isEmpty()) {
            Kind result = rules.get(candidate);
            if (result!=null) return result;
            int dot = candidate.indexOf('.');
            if (dot<0) break;
            candidate = candidate.substring(dot+1);
        }
        return null;
    }

    // Only for page-initiated top-level navigations. Keep typed URLs separate.
    public boolean adNavigation(String top,String url) {
        if (top.isEmpty() || !adsEnabled(top)) return false;
        String target=host(url);
        if (top.equals(target) || match(target)!=Kind.AD) return false;
        ads.incrementAndGet();
        return true;
    }

    public boolean block(String top,String url,boolean mainFrame) {
        if (mainFrame || paused(top)) return false;
        if (url==null) return false;
        URI uri;
        try { uri=URI.create(url); } catch (IllegalArgumentException invalid) { return false; }
        String target = host(uri);
        if (target.isEmpty()) return false;
        Kind result = SiteFilters.classify(top,target,uri,enabled(STRICT));
        if (result==null && !target.equals(top)) result=match(target);
        if (result==Kind.AD && !adsEnabled(top) || result==Kind.TRACKER && !enabled(TRACKERS)) return false;
        if (result==null) return false;
        (result==Kind.AD ? ads : trackers).incrementAndGet();
        return true;
    }
}
