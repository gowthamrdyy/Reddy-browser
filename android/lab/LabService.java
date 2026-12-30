package org.reddybrowser.mobile;

import android.net.VpnService;
import android.os.ParcelFileDescriptor;
import android.os.Binder;
import android.os.IBinder;
import android.content.Intent;

/** Disposable emulator only. No gateway, no forwarding, no packet reads. */
public final class LabService extends VpnService {
    private ParcelFileDescriptor tun;
    private boolean revoked;
    final class Local extends Binder { LabService service(){return LabService.this;} }
    @Override public IBinder onBind(Intent i){
        return SERVICE_INTERFACE.equals(i.getAction())?super.onBind(i):new Local();
    }
    synchronized boolean openLab() throws Exception {
        closeLab();
        if(prepare(this)!=null)return false;
        revoked=false;
        tun=new Builder().setSession("Reddy isolated route test")
            .addAllowedApplication(getPackageName())
            .addAddress("192.0.2.1",32).addRoute("192.0.2.2",32)
            .allowFamily(android.system.OsConstants.AF_INET6).establish();
        return tun!=null;
    }
    synchronized String status(){
        return revoked?"Consent revoked":tun==null?"Disconnected":"Lab route open · No gateway";
    }
    synchronized void closeLab(){
        if(tun==null)return;
        try{tun.close();}catch(java.io.IOException ignored){}finally{tun=null;}
    }
    @Override public synchronized void onRevoke(){revoked=true;closeLab();super.onRevoke();}
    @Override public void onDestroy(){closeLab();super.onDestroy();}
}
