package org.reddybrowser.mobile;

public enum Profile {
    PERSONAL("Personal","personal",0xff172033),
    WORK("Work","work",0xff164b50),
    STUDY("Study","study",0xff493476),
    PRIVATE("Private","private",0xff32203f);

    public final String label, key;
    public final int color;
    Profile(String label,String key,int color) {
        this.label=label;
        this.key=key;
        this.color=color;
    }

    public String preferences() {
        return this==PERSONAL ? "local" : "local_"+key;
    }

    public static Profile forProcess(String pkg,String process) {
        if (pkg.equals(process)) return PERSONAL;
        for (Profile p:values())
            if (p!=PERSONAL && (pkg+":"+p.key).equals(process)) return p;
        throw new IllegalStateException("Unknown browser profile process");
    }
    // The only routable address is a bare HTTPS DNS origin. No redirects,
    // path components, signed queries, credentials or fragments are forwarded.
    public static String routeOrigin(String url) {
        if(!Navigation.allowed(url) || url.length()>262)return "";
        java.net.URI uri=java.net.URI.create(url);
        String host=uri.getHost().toLowerCase(java.util.Locale.ROOT);
        String origin="https://"+host;
        if(!url.equalsIgnoreCase(origin) && !url.equalsIgnoreCase(origin+"/"))return "";
        if(!host.matches("[a-z0-9.-]+[.][a-z]{2,63}") || host.contains(".."))return "";
        return origin;
    }
    public Profile destination(String name,String url,boolean restricted) {
        if(restricted || this==PRIVATE || routeOrigin(url).isEmpty())return null;
        for(Profile p:values())if(p!=PRIVATE && p!=this && p.key.equals(name))return p;
        return null;
    }
}
