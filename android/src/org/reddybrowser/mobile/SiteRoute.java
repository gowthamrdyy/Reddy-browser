package org.reddybrowser.mobile;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Session-scoped top-level choices. No URL, query, or profile data is persisted. */
public final class SiteRoute {
    public static final String COMPANION="org.reddybrowser.sites";
    private final Set<String> hosts=ConcurrentHashMap.newKeySet();
    public boolean selected(String url){
        return Navigation.allowed(url) && hosts.contains(Protection.host(url));
    }
    public boolean add(String url){
        if(!Navigation.allowed(url) || hosts.size()>=32)return false;
        return hosts.add(Protection.host(url));
    }
    public void remove(String host){hosts.remove(host);}
    public String[] list(){return hosts.toArray(new String[0]);}
    public static boolean usable(boolean vpn,boolean internet,boolean validated,boolean captive){
        return vpn && internet && validated && !captive;
    }
}
