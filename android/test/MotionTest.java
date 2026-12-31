import org.reddybrowser.mobile.Motion;
import java.util.Arrays;
import java.util.List;

public final class MotionTest {
    public static void main(String[] args) {
        for(int hz:new int[]{60,90,120,144,165,240}){
            assert Math.abs(Motion.duration(160,hz)-160)<=9;
            assert Motion.missed(Math.round(1e9/hz),hz)==0;
            assert Motion.missed(Math.round(3e9/hz),hz)==2;
        }
        assert Motion.duration(180,Float.NaN)==180;
        List<String> tabs=Arrays.asList("a1","b1","hidden","a2","b2","private");
        assert Motion.islands(tabs,t->t.length()==2?t.substring(0,1):"")
            .equals(Arrays.asList("a1","a2","b1","b2","hidden","private"));
        assert tabs.get(1).equals("b1");
    }
}
