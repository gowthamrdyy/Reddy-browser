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
        same(Navigation.Engine.from("unknown"),Navigation.Engine.DUCK);
        same(Navigation.Engine.from("BING"),Navigation.Engine.BING);
        same(Navigation.resolve("a+b & c",Navigation.Engine.GOOGLE),"https://www.google.com/search?q=a%2Bb+%26+c");
        same(Navigation.resolve("sample query",Navigation.Engine.BING),"https://www.bing.com/search?q=sample+query");
        same(Navigation.resolve("hello world", Navigation.Engine.BRAVE),"https://search.brave.com/search?q=hello+world");
        for (Navigation.Engine engine : Navigation.Engine.values()) {
            same(Navigation.resolve("example.org",engine),"https://example.org");
            same(Navigation.resolve("javascript:test",engine),null);
            same(Navigation.resolve("అ".repeat(1024),engine),null);
        }
        same(Navigation.resolve("!G example.org"),"https://www.google.com/search?q=example.org");
        same(Navigation.resolve("!br a&b"),"https://search.brave.com/search?q=a%26b");
        same(Navigation.resolve("!b test"),"https://www.bing.com/search?q=test");
        same(Navigation.resolve("!d test", Navigation.Engine.GOOGLE),"https://duckduckgo.com/?q=test");
        same(Navigation.resolve("!g "),null);
        var bookmarks = java.util.Set.of("https://example.org/", "https://site.org/example");
        var history = java.util.List.of("https://example.org/", "https://example.com/",
            "https://example.org/?secret", "https://example.org/#secret", "file:///example");
        same(Navigation.suggestions("EXAM",bookmarks,history),java.util.List.of(
            "https://example.org/","https://example.com/","https://site.org/example"));
        same(Navigation.suggestions("e",bookmarks,history).size(),0);
        same(Navigation.suggestions("!g exam",bookmarks,history).size(),0);
        same(Navigation.suggestions("https://exam",bookmarks,history).size(),3);
        same(Navigation.suggestions("example",java.util.Set.of(),java.util.List.of(
            "https://example.org/1","https://example.org/2","https://example.org/3",
            "https://example.org/4","https://example.org/5","https://example.org/6")).size(),5);
        System.out.println("Navigation checks passed: " + passed);
    }
}
