package org.reddybrowser.mobile;

import java.util.*;

public final class Motion {
    private Motion() {}
    // Round once, never stretch a transition just because the display is faster.
    public static int duration(int ms,float hz){
        if(!(hz>=24 && hz<=500))return ms;
        return Math.round(Math.max(1,Math.round(ms*hz/1000f))*1000f/hz);
    }
    public static int missed(long delta,float hz){
        if(delta<=0 || !(hz>=24 && hz<=500))return 0;
        return Math.max(0,Math.round(delta*hz/1_000_000_000f)-1);
    }
    // Order by first appearance. Hidden and manually grouped tabs have an empty key.
    public static <T> List<T> islands(List<T> tabs,java.util.function.Function<T,String> key){
        List<List<T>> order=new ArrayList<>();
        Map<String,List<T>> groups=new HashMap<>();
        for(T tab:tabs){
            String site=key.apply(tab);
            List<T> group=groups.get(site);
            if(group==null){
                group=new ArrayList<>();
                order.add(group);
                if(!site.isEmpty())groups.put(site,group);
            }
            group.add(tab);
        }
        List<T> result=new ArrayList<>();
        for(List<T> group:order)result.addAll(group);
        return result;
    }
}
