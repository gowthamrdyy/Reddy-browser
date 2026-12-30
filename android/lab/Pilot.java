package org.reddybrowser.mobile;

/** Offline lab model. Never use a transport flag as evidence of gateway health. */
final class Pilot {
    enum State { DISCONNECTED, CONSENT, CONNECTING, VERIFIED, INTERRUPTED, REVOKED }
    enum Budget { OPEN, WARNING, FREEZE, STOP }
    State state=State.DISCONNECTED;
    private long epoch;
    private boolean enrolled;

    static Budget budget(long usedGB,long limitGB) {
        if(usedGB<0 || limitGB<=0 || usedGB>=limitGB)return Budget.STOP;
        double fraction=(double)usedGB/limitGB;
        if(fraction>=0.85)return Budget.FREEZE;
        return fraction>=0.70?Budget.WARNING:Budget.OPEN;
    }
    static boolean admit(int current,boolean expansion,long usedGB,long limitGB){
        return current>=0 && current<(expansion?25:10) && budget(usedGB,limitGB).ordinal()<Budget.FREEZE.ordinal();
    }
    boolean enroll(int count,boolean expansion,long usedGB,long limitGB){
        if(state!=State.DISCONNECTED || enrolled || !admit(count,expansion,usedGB,limitGB))return false;
        enrolled=true;
        return true;
    }
    long request(){
        if(!enrolled || state!=State.DISCONNECTED)throw new IllegalStateException();
        state=State.CONSENT;
        return ++epoch;
    }
    void answer(long attempt,boolean ok){
        if(attempt!=epoch || state!=State.CONSENT)return;
        if(ok)state=State.CONNECTING;
        else disconnect();
    }
    void check(long attempt,boolean handshake,boolean ipv4,boolean ipv6,boolean dns){
        if(attempt!=epoch || (state!=State.CONNECTING && state!=State.VERIFIED))return;
        if(handshake && ipv4 && ipv6 && dns)state=State.VERIFIED;
        else {state=State.INTERRUPTED;epoch++;}
    }
    void disconnect(){ epoch++; if(state!=State.REVOKED)state=State.DISCONNECTED; }
    void revoke(){ epoch++; enrolled=false; state=State.REVOKED; }
    void remove(){ epoch++; enrolled=false; state=State.DISCONNECTED; }
}
