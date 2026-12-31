import org.reddybrowser.mobile.*;
import java.io.*;
import java.util.*;

public class ArchiveTest {
    public static void main(String[] args) throws Exception {
        assert ReleaseVersion.newer("0.6.0-alpha.13","0.6.0-alpha.9");
        assert ReleaseVersion.newer("0.6.0","0.6.0-rc.1");
        assert !ReleaseVersion.newer("0.6.0-alpha.20","0.6.0-beta.1");
        assert !ReleaseVersion.newer("1.0.0/evil","0.6.0");
        ProfileArchive a=new ProfileArchive();
        String url="https://example.org/";
        a.links.add(url);a.folders.put(url,"Notes");a.engine="GOOGLE";
        a.tabs=Session.write(Arrays.asList(url,""),0,Arrays.asList("Read",""),Arrays.asList(true,false));
        a.history=url;
        a.study=StudyData.write(false,Arrays.asList(new StudyData("Note",url,"",true)));
        char[] pass="test password only".toCharArray();
        byte[] b=a.seal(pass);
        ProfileArchive copy=ProfileArchive.open(new ByteArrayInputStream(b),pass);
        assert copy.links.equals(a.links) && copy.folders.equals(a.folders);
        assert copy.study.equals(a.study) && copy.tabs.equals(a.tabs) && copy.history.equals(url);
        assert copy.engine.equals(a.engine);
        try {ProfileArchive.open(new ByteArrayInputStream(b),"incorrect password".toCharArray());throw new AssertionError();}
        catch(java.security.GeneralSecurityException expected){}
        b[b.length-1]^=1;
        try {ProfileArchive.open(new ByteArrayInputStream(b),pass);throw new AssertionError();}
        catch(java.security.GeneralSecurityException expected){}
        assert SiteFilters.classify("www.youtube.com","www.youtube.com",java.net.URI.create("https://www.youtube.com/api/stats/atr"),false)==Protection.Kind.AD;
        assert SiteFilters.classify("www.youtube.com","www.youtube.com",java.net.URI.create("https://www.youtube.com/api/stats/attribute"),false)==null;
        assert SiteFilters.classify("www.youtube.com","video.googlevideo.com",java.net.URI.create("https://video.googlevideo.com/videoplayback"),true)==null;
        System.out.println("Archive and path checks passed");
    }
}
