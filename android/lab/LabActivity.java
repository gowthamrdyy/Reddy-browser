package org.reddybrowser.mobile;

import android.app.Activity;
import android.content.*;
import android.net.*;
import android.os.*;
import android.widget.*;

/** Only compiled by lab/build.py. Never request VPN consent from the browser. */
public final class LabActivity extends Activity implements ServiceConnection {
    private LabService service;
    private boolean bound;
    private Button start;
    private TextView status;
    private final Runnable refresh=new Runnable(){
        public void run(){
            if(service==null)return;
            status.setText(service.status());
            status.postDelayed(this,500);
        }
    };
    @Override protected void onCreate(Bundle saved){
        super.onCreate(saved);
        status=new TextView(this);
        setContentView(status);
        if(!Build.FINGERPRINT.contains("generic") && !Build.MODEL.contains("sdk_gphone")){
            status.setText("Disposable emulator required");return;
        }
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(48,64,48,48);
        TextView note=new TextView(this);
        note.setText("Reddy VPN lab\n\nOnly this test app and 192.0.2.2/32. No external gateway. Approval may replace existing VPN permission. Use a fresh emulator only. Uninstall to remove consent.");
        root.addView(note);
        root.addView(status);
        start=new Button(this);
        start.setText("Request Android consent");
        start.setEnabled(false);
        start.setOnClickListener(v->{
            status.removeCallbacks(refresh);
            ConnectivityManager cm=getSystemService(ConnectivityManager.class);
            NetworkCapabilities caps=cm.getNetworkCapabilities(cm.getActiveNetwork());
            if(caps==null || caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)){
                status.setText("Use an online emulator without another VPN");return;
            }
            try{
                Intent permission=VpnService.prepare(this);
                if(permission==null)openLab();
                else startActivityForResult(permission,10);
            }catch(RuntimeException denied){status.setText("VPN unavailable");}
        });
        root.addView(start);
        Button stop=new Button(this);
        stop.setText("Disconnect");
        stop.setOnClickListener(v->{if(service!=null){service.closeLab();status.setText(service.status());}});
        root.addView(stop);
        setContentView(root);
        bound=bindService(new Intent(this,LabService.class),this,BIND_AUTO_CREATE);
    }
    @Override public void onServiceConnected(ComponentName name,IBinder local){
        service=((LabService.Local)local).service();
        status.setText(service.status());
        start.setEnabled(true);
    }
    @Override public void onServiceDisconnected(ComponentName name){
        service=null;start.setEnabled(false);status.setText("Interrupted");
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=10)return;
        if(result==RESULT_OK)openLab();
        else status.setText("Consent declined · Disconnected");
    }
    private void openLab(){
        try{
            if(service!=null && service.openLab()){refresh.run();return;}
        }catch(Exception denied){if(service!=null)service.closeLab();}
        status.setText("Could not open lab route");
    }
    @Override protected void onStop(){
        status.removeCallbacks(refresh);
        if(service!=null){service.closeLab();status.setText(service.status());}
        super.onStop();
    }
    @Override protected void onDestroy(){
        if(bound)unbindService(this);
        super.onDestroy();
    }
}
