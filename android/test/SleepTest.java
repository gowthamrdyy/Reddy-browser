import org.reddybrowser.mobile.SleepPolicy;
import org.reddybrowser.mobile.SleepPolicy.State;
import org.reddybrowser.mobile.Session;
public class SleepTest {
    private static State state(int flags,long idle,long timeout,Boolean article) {
        return SleepPolicy.decide((flags&1)!=0,(flags&2)!=0,(flags&4)!=0,(flags&8)!=0,
            (flags&16)!=0,(flags&32)!=0,(flags&64)!=0,(flags&128)!=0,idle,timeout,article);
    }
    public static void main(String[] args) {
        for (int mask=1;mask<256;mask++) {
            assert state(mask,90000,60000,true)!=State.SLEEP;
            assert state(mask,90000,60000,null)!=State.CHECK_DOCUMENT;
        }
        assert state(0,59999,60000,true)==State.WAITING;
        assert state(0,60000,60000,null)==State.CHECK_DOCUMENT;
        assert state(0,60000,60000,false)==State.PROTECTED;
        assert state(0,60000,60000,true)==State.SLEEP;
        assert state(0,90000,0,true)==State.WAITING;
        assert SleepPolicy.previewBytes(true,512L<<20)==1<<20;
        assert SleepPolicy.previewBytes(false,128L<<20)==2<<20;
        assert SleepPolicy.previewBytes(false,512L<<20)==3<<20;
        assert SleepPolicy.previewBytes(true,16L<<20)==256*336*4;
        assert Session.LIMIT==12;
        assert Session.restore(false,true,"1\nhttps://a.test/\nhttps://b.test/").selected==1;
        assert Session.restore(true,true,"0\nhttps://a.test/").urls.isEmpty();
        assert Session.restore(false,false,"0\nhttps://a.test/").urls.isEmpty();
        System.out.println("255 combinations of sleep exclusions, timeout, unknown DOM and session gates passed");
    }
}
