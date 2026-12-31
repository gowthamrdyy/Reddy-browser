import java.util.Arrays;
import org.reddybrowser.mobile.StudyData;

public final class StudyTest {
    public static void main(String[] args) {
        String a="https://example.org/lecture?t=70", b="https://example.org/paper.pdf#page=9";
        StudyData pair=new StudyData("Physics",a,b,false);
        StudyData note=new StudyData("Study: one\nరెండు",b,"",true);
        String text=StudyData.write(false,Arrays.asList(pair,note));
        assert StudyData.read(false,"1:!:a:b\n"+text).get(0).text.equals(note.text);
        assert StudyData.read(false,text).get(1).partner.equals(b);
        assert StudyData.read(true,text).isEmpty();
        assert StudyData.write(true,Arrays.asList(pair,note)).isEmpty();
        assert !new StudyData("test",a,a,true).valid();
        assert !new StudyData("test",a,"file:///tmp/example",true).valid();
        assert !new StudyData("test","https://x@y.example/",b,false).valid();
        assert StudyData.fits(10,false,false) && !StudyData.fits(11,false,false);
        assert StudyData.fits(12,true,true) && !StudyData.fits(12,true,false);
        System.out.println("Study pair restore, note pinning, tab capacity and private gates passed");
    }
}
