import org.reddybrowser.mobile.Session;
import java.util.*;
public class SessionBench {
    static volatile int sink;
    public static void main(String[] args) {
        int n=Integer.parseInt(args[0]); List<String> urls=new ArrayList<>();
        for(int i=0;i<n;i++)urls.add("https://example.org/article/"+i);
        String s=Session.write(urls,n-1);
        long first=System.nanoTime();sink=Session.read(s).selected;
        long cold=System.nanoTime()-first;
        for(int i=0;i<2000;i++) sink+=Session.read(s).selected;
        long start=System.nanoTime();
        for(int i=0;i<10000;i++)sink+=Session.read(s).selected;
        System.out.println(n+" "+cold+" "+(System.nanoTime()-start)/10000);
    }
}
