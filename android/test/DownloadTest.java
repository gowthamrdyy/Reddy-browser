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
        assert ".mp4".equals(DownloadPolicy.extension(url,"video/mp4"));
        assert ".webm".equals(DownloadPolicy.extension(url,"video/webm"));
        assert ".m4a".equals(DownloadPolicy.extension(url,"audio/mp4"));
        assert DownloadPolicy.canOpen("Reddy-9.mp3","audio/mpeg");
        assert !DownloadPolicy.canOpen("Reddy-9.mp4","text/html");
        assert DownloadPolicy.extension("blob:https://example.org/a","video/mp4")==null;
        assert DownloadPolicy.extension(url,"application/dash+xml")==null;
        assert DownloadPolicy.filename("https://example.org/a/Lecture%201.mp4?token=x","video/mp4",2).equals("Lecture-1-2.mp4");
        assert DownloadPolicy.filename("https://example.org/%2F..%2Fclip.exe","video/mp4",3).equals("clip-3.mp4");
        assert DownloadPolicy.filename(url,"application/octet-stream",3)==null;
        assert "audio/mp4".equals(DownloadPolicy.retryMime("Lecture-1-2.m4a"));
        assert "video/webm".equals(DownloadPolicy.retryMime("Film-3.webm"));
        assert DownloadPolicy.retryMime("clip.mp4.exe")==null;
        assert "video/mp4".equals(DownloadPolicy.mediaMime("https://cdn.example.org/movie.MP4?token=a"));
        assert "audio/mp4".equals(DownloadPolicy.mediaMime("https://cdn.example.org/a.m4a"));
        for(String bad:new String[]{null,"blob:movie","http://example.org/a.mp4","https://x:y@site.org/a.mp4",
             "https://site.org/a.mp4.apk","https://site.org/go?x=a.mp4","https://site.org/file.m3u8"})
            assert DownloadPolicy.mediaMime(bad)==null;
        assert DownloadPolicy.fromPath("https://example.org/p.PNG?cache=1").equals("image/png");
        assert DownloadPolicy.fromPath("https://example.org/photo.jpeg").equals("image/jpeg");
        assert DownloadPolicy.fromPath("https://example.org/demo.gif").equals("image/gif");
        assert DownloadPolicy.fromPath("https://example.org/read.pdf#page=3").equals("application/pdf");
        assert DownloadPolicy.fromPath("https://example.org/file?next=movie.mp4")==null;
        assert DownloadPolicy.reason(403).equals("HTTP 403");
        assert DownloadPolicy.reason(1006).equals("Not enough space");
        for(String tail:new String[]{".pdf.EXE",".%61pk",".Ps1",".jar",".cmd%20","%E2%80%AEfoo.txt"}){
            assert DownloadPolicy.dangerous(url+tail);
            assert DownloadPolicy.fromPath(url+tail)==null;
        }
        System.out.println("Download checks passed");
    }
}
