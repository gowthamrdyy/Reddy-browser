import org.reddybrowser.mobile.Navigation;
import java.util.Objects;

public class NavigationTest {
    static int passed;
    static void same(Object actual, Object expected) {
        if (!Objects.equals(actual, expected)) throw new AssertionError(actual + " != " + expected);
        passed++;
    }
    public static void main(String[] args) {
        same(Navigation.resolve(" wikipedia.org "), "https://wikipedia.org");
        same(Navigation.resolve("http://example.org/a"), "https://example.org/a");
        same(Navigation.resolve("how to edit"), "https://duckduckgo.com/?q=how+to+edit");
        same(Navigation.resolve("a & b"), "https://duckduckgo.com/?q=a+%26+b");
        same(Navigation.origin("https://Example.org:445/q?test"), "https://example.org:445");
        same(Navigation.resolve("example.org:8443/path"), "https://example.org:8443/path");
        for (String s : new String[] {"javascript:alert(1)", "intent://host/path", "file:///sdcard/x",
                "content://files/a", "data:text/html,hello", "https://good.example@bad.example",
                "https://bad.example:70000/", "https:///path", "about:blank", " ", "//host", "user@example.invalid"}) {
            same(Navigation.allowed(s),false);
            same(Navigation.resolve(s),null);
        }
        same(Navigation.allowed("http://example.org"),false);
        same(Navigation.allowed("https://example.org"),true);
        System.out.println("Navigation checks passed: " + passed);
    }
}
