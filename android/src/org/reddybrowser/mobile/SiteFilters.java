package org.reddybrowser.mobile;

import java.net.URI;
import java.util.Locale;
import java.util.ArrayList;

/** Only match parsed request components. Never inspect or rewrite a media response. */
public final class SiteFilters {
    private SiteFilters() {}
    public static boolean youtube(String h) {
        return h.equals("youtube.com") || h.endsWith(".youtube.com")
            || h.equals("youtube-nocookie.com") || h.endsWith(".youtube-nocookie.com");
    }
    static boolean below(String path,String prefix) {
        return path.equals(prefix)||path.startsWith(prefix+"/");
    }
    public static Protection.Kind classify(String top,String target,URI url,boolean strict) {
        if(target.isEmpty())return null;
        String path=url.getRawPath();
        if(path==null)return null;
        if(youtube(top) && youtube(target)) {
            if(below(path,"/api/stats/atr") || below(path,"/api/stats/adrum") || below(path,"/pagead") || below(path,"/api/stats/ads") ||
               below(path,"/get_midroll_info") || below(path,"/youtubei/v1/player/ad_break"))
                return Protection.Kind.AD;
            if(strict && (below(path,"/api/stats/qoe") || below(path,"/youtubei/v1/log_event")))
                return Protection.Kind.TRACKER;
        }
        if(strict && !top.isEmpty() && !top.equals(target) &&
            ((target.equals("www.google-analytics.com") || target.equals("region1.google-analytics.com"))
                && (below(path,"/g/collect") || below(path,"/collect"))
            || target.equals("bat.bing.com") && below(path,"/action")
            || target.equals("www.clarity.ms") && below(path,"/tag")
            || target.equals("analytics.tiktok.com") && below(path,"/i18n/pixel")))
            return Protection.Kind.TRACKER;
        if(strict && !top.equals(target) && (target.equals("connect.facebook.net")
            && path.endsWith("/fbevents.js") || target.equals("www.facebook.com") && below(path,"/tr")
            || target.equals("www.googletagmanager.com") && below(path,"/gtag/js")))
            return Protection.Kind.TRACKER;
        return null;
    }
    // Called only after the active rule set has blocked the request.
    public static int emptyResponse(String top,String url) {
        if(!youtube(top) || !youtube(Protection.host(url)))return 0;
        String path=URI.create(url).getRawPath();
        if(below(path,"/youtubei/v1/player/ad_break") || below(path,"/youtubei/v1/log_event") ||
            below(path,"/get_midroll_info"))return 200;
        if(below(path,"/api/stats/atr") || below(path,"/api/stats/adrum") || below(path,"/api/stats/ads") || below(path,"/api/stats/qoe") ||
            below(path,"/pagead"))return 204;
        return 0;
    }
    public static String clean(String url) {
        if(!Navigation.allowed(url) || url.contains("#"))return url;
        URI u=URI.create(url);
        String q=u.getRawQuery();
        if(q==null || q.isEmpty() || q.contains(";") || Protection.host(url).endsWith("googlevideo.com")
            || !PreviewPolicy.ordinary(url.substring(0,url.indexOf('?'))))return url;
        ArrayList<String> keep=new ArrayList<>();
        for(String pair:q.split("&",-1)){
            String key=pair.split("=",2)[0].toLowerCase(Locale.ROOT);
            if(key.contains("%")||key.matches(".*(sig|auth|code|pay|key|secret|token|session|redirect|credential|expires|state|nonce|policy|hash|checkout).*"))return url;
            if(!key.startsWith("utm_") && !key.matches("fbclid|gclid|msclkid|dclid|mc_eid|gbraid|wbraid|ttclid|twclid|yclid|igshid|mc_cid"))keep.add(pair);
        }
        return url.substring(0,url.indexOf('?'))+(keep.isEmpty()?"":"?"+String.join("&",keep));
    }
}
