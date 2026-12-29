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
}
