import java.util.*;
import org.reddybrowser.mobile.Session;

public class SessionTest {
    public static void main(String[] args) {
        List<String> urls = Arrays.asList("", "https://example.org/a?b=c#test", "");
        Session s = Session.read(Session.write(urls, 1));
        assert s.urls.equals(urls) && s.selected == 1;
        for (String bad : Arrays.asList(null, "", "x\na", "-1\n", "1\n", "0" + "\n".repeat(13)))
            assert Session.read(bad).urls.isEmpty();
        assert Session.read("0\nfile:///etc\nhttp://example.org\nhttps://user@example.org").urls.equals(Arrays.asList("", "", ""));
        assert Session.write(Arrays.asList("a\nhttps://example.org"), 0).equals("0\n");
        assert Session.read(Session.write(Collections.nCopies(12, ""), 11)).urls.size() == 12;
        assert Session.write(Collections.nCopies(13, ""), 0).isEmpty();
        assert Session.matches("New Tab","","  ");
        assert Session.matches("My Article","https://example.org"," ARTICLE ");
        assert Session.matches("My Article","https://example.org","ExAmPlE");
        assert !Session.matches("My Article","https://example.org","missing");
        System.out.println("Session checks passed");
    }
}
