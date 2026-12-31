package org.reddybrowser.mobile;

import java.util.ArrayList;
import java.util.List;
import java.util.Base64;
import java.nio.charset.StandardCharsets;

/** Explicitly saved sources. Session history and private tabs never feed this list. */
public final class StudyData {
    public final String text, url, partner;
    public final boolean pinned;

    public StudyData(String text, String url, String partner, boolean pinned) {
        this.text=text.trim(); this.url=url; this.partner=partner; this.pinned=pinned;
    }
    public boolean valid() {
        return !text.isEmpty() && text.length() <= (partner.isEmpty()?4000:60)
            && url.length() <= 3000 && partner.length() <= 3000
            && Navigation.allowed(url) && (partner.isEmpty() ||
                (Navigation.allowed(partner) && !partner.equals(url)));
    }
    private static String encode(String s) {
        return Base64.getEncoder().encodeToString(s.getBytes(StandardCharsets.UTF_8));
    }
    private static String decode(String s) {
        return new String(Base64.getDecoder().decode(s),StandardCharsets.UTF_8);
    }
    public static String write(boolean restricted,List<StudyData> items) {
        if(restricted)return "";
        StringBuilder result=new StringBuilder();
        for(StudyData item:items) if(item.valid())
            result.append(item.pinned?'1':'0').append(':').append(encode(item.text)).append(':')
                .append(encode(item.url)).append(':').append(encode(item.partner)).append('\n');
        return result.toString();
    }
    public static ArrayList<StudyData> read(boolean restricted,String data) {
        ArrayList<StudyData> result=new ArrayList<>();
        if(restricted || data==null || data.length()>3000000)return result;
        for(String line:data.split("\n",101)) {
            String[] fields=line.split(":",-1);
            if(fields.length!=4 || !(fields[0].equals("0") || fields[0].equals("1")))continue;
            try {
                StudyData item=new StudyData(decode(fields[1]),decode(fields[2]),decode(fields[3]),fields[0].equals("1"));
                if(item.valid())result.add(item);
            } catch(IllegalArgumentException invalid) { /* Ignore only this record. */ }
            if(result.size()==100)break;
        }
        result.sort((a,b)->Boolean.compare(b.pinned,a.pinned));
        return result;
    }
    public static boolean fits(int open,boolean first,boolean second) {
        return open+(first?0:1)+(second?0:1)<=Session.LIMIT;
    }
}
