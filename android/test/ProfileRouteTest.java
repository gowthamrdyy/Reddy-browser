import org.reddybrowser.mobile.Profile;
public final class ProfileRouteTest {
    public static void main(String[] args) {
        String safe="https://college.example/";
        assert Profile.routeOrigin(safe).equals("https://college.example");
        for(String invalid:new String[]{"https://a@college.example","http://college.example/",
            safe+"?code=123",safe+"#token",safe+"login",safe+"%2f","https://example.org:444/",
            "https://127.0.0.1","https://localhost","https://bad..example/"})
            assert Profile.routeOrigin(invalid).isEmpty();
        for(Profile source:Profile.values())for(Profile dest:Profile.values()){
            boolean allowed=source!=dest && source!=Profile.PRIVATE && dest!=Profile.PRIVATE;
            assert (source.destination(dest.key,safe,false)==dest)==allowed;
            assert source.destination(dest.key,safe,true)==null;
            assert source.destination(dest.key,safe+"?code=x",false)==null;
        }
        System.out.println("Profile route matrix, private exclusion and sensitive URL tests passed");
    }
}
