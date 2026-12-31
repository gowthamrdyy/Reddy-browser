package org.reddybrowser.mobile;

public final class ReleaseVersion {
    private static int[] parse(String v){
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("([0-9]{1,6})\\.([0-9]{1,6})\\.([0-9]{1,6})(?:-(alpha|beta|rc)\\.([0-9]{1,6}))?").matcher(v);
        if(!m.matches())return null;
        int channel=m.group(4)==null?3:java.util.Arrays.asList("alpha","beta","rc").indexOf(m.group(4));
        return new int[]{Integer.parseInt(m.group(1)),Integer.parseInt(m.group(2)),Integer.parseInt(m.group(3)),channel,channel==3?0:Integer.parseInt(m.group(5))};
    }
    public static boolean newer(String candidate,String installed){
        int[] a=parse(candidate), b=parse(installed);
        if(a==null || b==null)return false;
        for(int i=0;i<a.length;i++)if(a[i]!=b[i])return a[i]>b[i];
        return false;
    }
}
