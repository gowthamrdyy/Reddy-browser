import org.reddybrowser.mobile.*;
import java.util.*;

public class PreviewTest {
    public static void main(String[] args) {
        String root="https://example.org/";
        for(String tail:new String[]{"login","Sign-in","account","payment","checkout","%6cogin","?code=1","#token"})
            assert !PreviewPolicy.ordinary(root+tail);
        assert !PreviewPolicy.eligible(true,true,root,root);
        assert !PreviewPolicy.eligible(false,false,root,root);
        assert !PreviewPolicy.eligible(false,true,root,root+"next");
        assert PreviewPolicy.eligible(false,true,root,root);
        List<String> pages=new ArrayList<>();
        List<String> groups=new ArrayList<>();
        List<Boolean> pins=new ArrayList<>();
        for(int i=0;i<12;i++){
            pages.add(root+i);
            groups.add(i%2==0?"Study":"");
            pins.add(i==0);
        }
        assert PreviewPolicy.move(pages,root+"7",root+"3");
        assert pages.get(3).equals(root+"7");
        assert !PreviewPolicy.move(pages,"missing",root+"1");
        for(int i=0;i<20;i++){
            int active=(i*5)%12;
            Session session=Session.read(Session.write(pages,active,groups,pins));
            assert session.selected==active && session.urls.equals(pages);
            assert session.groups.equals(groups) && session.pinned.equals(pins);
        }
        System.out.println("Preview eligibility, reorder and 20 session round trips across 12 URLs passed");
    }
}
