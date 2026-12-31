import org.reddybrowser.mobile.LibraryData;
import java.util.*;

public class LibraryTest {
    public static void main(String[] args) {
        String url="https://example.org/";
        assert LibraryData.sameMeetingSite(url,"https://EXAMPLE.org:443/room",url);
        for(String bad:new String[]{"http://example.org","https://other.example.org","https://example.org:8443",
                "https://attacker@example.org","file:///local","",null}){
            assert !LibraryData.sameMeetingSite(bad,url,url);
            assert !LibraryData.sameMeetingSite(url,bad,url);
            assert !LibraryData.sameMeetingSite(url,url,bad);
            assert !LibraryData.sameMeetingSite(bad,bad,bad) || org.reddybrowser.mobile.Navigation.allowed(bad);
        }
        List<String> history = new ArrayList<>();
        for(int i=0;i<110;i++) LibraryData.visit(history,url+i);
        LibraryData.visit(history,"file:///test");
        LibraryData.visit(history,url+90);
        assert history.size()==100 && history.get(0).equals(url+90);
        assert !history.contains(url+9);
        assert LibraryData.read(String.join("\n",history)).equals(history);
        assert LibraryData.read("junk\n"+url+"\n"+url).equals(Collections.singletonList(url));
        assert LibraryData.name("  College  ").equals("College");
        assert LibraryData.name("a\tb").isEmpty();
        assert LibraryData.name("x".repeat(33)).isEmpty();
        Map<String,String> folders=Collections.singletonMap(url,"Reading");
        Set<String> stored=LibraryData.encode(folders);
        assert LibraryData.folders(stored,Collections.singleton(url)).equals(folders);
        assert LibraryData.folders(stored,Collections.emptySet()).isEmpty();
        assert LibraryData.progress(10,0)==-1;
        assert LibraryData.progress(15,10)==100;
        assert LibraryData.progress(7,10)==70;
        List<String> visits = new ArrayList<>(Arrays.asList("https://EXAMPLE.org:443/path","https://example.org/?id=1",
            "https://example.org:8443/","https://sub.example.org/","https://example.org.evil/"));
        LibraryData.forget(visits,"https://example.org");
        assert visits.equals(Arrays.asList("https://example.org:8443/","https://sub.example.org/","https://example.org.evil/"));
        assert LibraryData.site("file:///a").isEmpty();
        assert LibraryData.site("https://user@example.org").isEmpty();
        System.out.println("History, bookmark folder and transfer progress checks passed");
    }
}
