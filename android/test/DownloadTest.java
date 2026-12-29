import org.reddybrowser.mobile.DownloadPolicy;

public class DownloadTest {
    public static void main(String[] args) {
        String url = "https://example.org/file";
        assert ".pdf".equals(DownloadPolicy.extension(url, "APPLICATION/PDF"));
        assert ".png".equals(DownloadPolicy.extension(url, "image/png"));
        assert ".jpg".equals(DownloadPolicy.extension(url, "image/jpeg"));
        assert ".webp".equals(DownloadPolicy.extension(url, "image/webp"));
        assert ".txt".equals(DownloadPolicy.extension(url, "text/plain"));
        for (String bad : new String[]{null,"file:///a","blob:https://example.org/x",
                "http://example.org","https://user@example.org"})
            assert DownloadPolicy.extension(bad,"text/plain") == null;
        for (String bad : new String[]{null,"text/html","image/svg+xml","application/octet-stream",
                "application/vnd.android.package-archive","text/plain;name=example.exe"})
            assert DownloadPolicy.extension(url,bad) == null;
        assert DownloadPolicy.canOpen("Reddy-12.pdf","application/pdf");
        assert !DownloadPolicy.canOpen("Reddy-12.pdf","text/html");
        assert !DownloadPolicy.canOpen("Reddy-12.pdf","image/png");
        assert !DownloadPolicy.canOpen("Reddy-12.pdf",null);
        System.out.println("Download checks passed");
    }
}
