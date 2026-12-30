import org.reddybrowser.mobile.SiteRoute;
public class SiteRouteTest {
    public static void main(String[] args){
        SiteRoute sites=new SiteRoute();
        assert sites.add("https://EXAMPLE.org./watch?token=hidden");
        assert sites.list()[0].equals("example.org");
        assert sites.selected("https://example.org/next");
        assert !sites.selected("https://other.example.org/");
        assert !sites.selected("https://example.org.evil.test/");
        assert !sites.selected("https://fake.test/?example.org");
        assert !sites.add("https://a@evil.test/");
        assert !sites.add("http://example.org/");
        assert !new SiteRoute().selected("https://example.org/");
        sites.remove("example.org");
        assert !sites.selected("https://example.org/");
        for(int i=0;i<16;i++)
            assert SiteRoute.usable((i&1)!=0,(i&2)!=0,(i&4)!=0,(i&8)!=0)==(i==7);
        System.out.println("Selected-site matching, removal, session isolation and 16 VPN states passed");
    }
}
