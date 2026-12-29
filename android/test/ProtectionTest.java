import org.reddybrowser.mobile.PrivateStore;
import org.reddybrowser.mobile.Protection;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Stream;

public class ProtectionTest {
    public static void main(String[] args) throws Exception {
        Protection p = new Protection(new FileInputStream("res/raw/protection.txt"));
        assert p.size()>=90;
        String top = "news.example";
        String ad = "https://ads.doubleclick.net/a";
        assert !p.block(top,ad,true);
        assert !p.block("ads.doubleclick.net",ad,false);
        assert !p.block(top,"https://notdoubleclick.net/",false);
        assert !p.block(top,"https://doubleclick.net.evil.test/",false);
        assert !p.block(top,"https://news.example/?next=doubleclick.net",false);
        assert !p.block(top,"data:text/html,hello",false);
        assert p.block(top,ad,false);
        assert p.block(top,"https://WWW.Google-Analytics.com./a",false);
        assert p.block(top,"https://stats.g.doubleclick.net/",false);
        p.setPaused(top,true);
        assert !p.block(top,ad,false);
        assert p.block("other.example",ad,false);
        p.setPaused(top,false);
        assert p.block(top,ad,false);
        assert p.ads.get()==3 && p.trackers.get()==2;
        try {
            new Protection(new ByteArrayInputStream("ad .".getBytes()));
            throw new AssertionError("Invalid rule accepted");
        } catch (IllegalArgumentException expected) {}
        Path sandbox=Files.createTempDirectory("reddy-private-test");
        try {
            File files=Files.createDirectory(sandbox.resolve("files")).toFile();
            File cache=Files.createDirectory(sandbox.resolve("cache")).toFile();
            File data=sandbox.toFile();
            Path personal=Files.createDirectory(sandbox.resolve("app_webview"));
            Path keep=Files.createFile(personal.resolve("keep"));
            Path work=Files.createDirectory(sandbox.resolve("app_webview_work"));
            String suffix;
            try (PrivateStore active = new PrivateStore(files)) {
                suffix=active.suffix;
                Path store=Files.createDirectory(sandbox.resolve("app_webview_"+suffix));
                Files.createFile(store.resolve("Cookies"));
                Files.createSymbolicLink(store.resolve("link"),personal);
                Files.createDirectories(cache.toPath().resolve("webview_"+suffix).resolve("http"));
                assert !PrivateStore.sweep(files,data,cache);
                assert Files.exists(store.resolve("Cookies"));
            }
            try (PrivateStore next = new PrivateStore(files)) {
                assert !suffix.equals(next.suffix);
                assert !PrivateStore.sweep(files,data,cache);
                assert !Files.exists(sandbox.resolve("app_webview_"+suffix));
                assert !Files.exists(cache.toPath().resolve("webview_"+suffix));
                assert Files.exists(keep) && Files.exists(work);
            }
            assert PrivateStore.sweep(files,data,cache);
        } finally {
            try (Stream<Path> paths=Files.walk(sandbox)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toArray(Path[]::new)) Files.delete(path);
            }
        }
        System.out.println("Protection, exception, counter and private storage checks passed");
    }
}
