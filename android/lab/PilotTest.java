package org.reddybrowser.mobile;
import static org.reddybrowser.mobile.Pilot.State.*;
import static org.reddybrowser.mobile.Pilot.Budget.*;

public final class PilotTest {
    public static void main(String[] args){
        assert Pilot.budget(6999,10000)==OPEN && Pilot.budget(7000,10000)==WARNING;
        assert Pilot.budget(8500,10000)==FREEZE && Pilot.budget(10000,10000)==STOP;
        assert !Pilot.admit(9,false,-1,10000) && !Pilot.admit(0,false,0,0);
        assert !Pilot.admit(1,false,8500,10000) && !Pilot.admit(10,false,100,10000);
        assert Pilot.admit(24,true,100,10000) && !Pilot.admit(25,true,100,10000);
        for(int mask=0;mask<16;mask++){
            Pilot p=new Pilot();
            assert p.enroll(9,false,100,10000);
            long denied=p.request();
            p.answer(denied,false);
            assert p.state==DISCONNECTED;
            long id=p.request();
            p.answer(denied,true);
            assert p.state==CONSENT;
            p.answer(id,true);
            assert p.state==CONNECTING;
            p.check(id,(mask&1)>0,(mask&2)>0,(mask&4)>0,(mask&8)>0);
            assert p.state==(mask==15?VERIFIED:INTERRUPTED);
            p.check(id,false,true,true,true);
            p.check(id,true,true,true,true);
            assert p.state==INTERRUPTED;
            p.disconnect();
            long next=p.request();
            p.answer(next,true);
            p.revoke();
            p.check(next,true,true,true,true);
            assert p.state==REVOKED;
            p.remove();
            assert p.state==DISCONNECTED;
            try{p.request();throw new AssertionError();}catch(IllegalStateException expected){}
        }
        System.out.println("VPN lab model passed: consent, 16 route and health cases, gateway loss, revocation, removal and quota gates");
    }
}
