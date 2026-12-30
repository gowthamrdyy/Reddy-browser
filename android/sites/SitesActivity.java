package org.reddybrowser.mobile;

import android.app.Activity;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.net.*;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import java.io.ByteArrayInputStream;

/** Separate Android UID so an existing VPN client can include only this window. */
public final class SitesActivity extends Activity {
    private static final String BROWSER="org.reddybrowser.mobile";
    private ConnectivityManager connectivity;
    private Network route;
    private volatile Network permitted;
    private String initial;
    private WebView page;
    private LinearLayout root;
    private TextView status, detail;
    private Button retry;
    private boolean watching;
    private long since, rx, tx;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final ConnectivityManager.NetworkCallback listener=new ConnectivityManager.NetworkCallback(){
        @Override public void onLost(Network n){if(n.equals(route))interrupt();}
        @Override public void onAvailable(Network n){if(route!=null && !route.equals(n))interrupt();}
        @Override public void onCapabilitiesChanged(Network n,NetworkCapabilities c){
            if(n.equals(route) && !usable(c))interrupt();
        }
    };
    private static boolean usable(NetworkCapabilities c){
        return c!=null && SiteRoute.usable(c.hasTransport(NetworkCapabilities.TRANSPORT_VPN),
            c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
            c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
            c.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL));
    }
    private Network active(){
        Network n=connectivity.getActiveNetwork();
        return n!=null && usable(connectivity.getNetworkCapabilities(n))?n:null;
    }
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView text(int size){
        TextView v=new TextView(this);
        v.setTypeface(getResources().getFont(R.font.inter));
        v.setTextSize(size);
        v.setTextColor(0xff153e40);
        v.setPadding(dp(18),dp(10),dp(18),dp(10));
        root.addView(v,-1,-2);
        return v;
    }
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        connectivity=getSystemService(ConnectivityManager.class);
        root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xfff4f7f8);
        setContentView(root);
        status=text(18);
        status.setTypeface(status.getTypeface(),Typeface.BOLD);
        detail=text(14);
        LinearLayout actions=new LinearLayout(this);
        retry=new Button(this);
        retry.setText("Retry with VPN");
        retry.setOnClickListener(v->open());
        Button close=new Button(this);
        close.setText("Close");
        close.setOnClickListener(v->finish());
        actions.addView(retry,new LinearLayout.LayoutParams(0,dp(48),1));
        Button clear=new Button(this);
        clear.setText("Clear data");
        clear.setOnClickListener(v->new android.app.AlertDialog.Builder(this)
            .setTitle("Clear Sites cookies and storage?")
            .setMessage("Closes this page and signs you out of sites in the companion app. Regular Reddy is unaffected.")
            .setNegativeButton("Cancel",null)
            .setPositiveButton("Clear",(dialog,id)->{
                if(page!=null)page.clearCache(true);
                dispose();
                WebStorage.getInstance().deleteAllData();
                CookieManager.getInstance().removeAllCookies(removed->finish());
            }).show());
        actions.addView(clear,new LinearLayout.LayoutParams(0,dp(48),1));
        actions.addView(close,new LinearLayout.LayoutParams(0,dp(48),1));
        root.addView(actions,-1,-2);
        String caller=getCallingPackage();
        if(BROWSER.equals(caller) && getPackageManager().checkSignatures(caller,getPackageName())
                ==PackageManager.SIGNATURE_MATCH){
            String url=getIntent().getStringExtra("address");
            if(Navigation.allowed(url))initial=url;
        }
        if(initial==null){
            status.setText("Reddy Sites");
            detail.setText("Choose only Reddy Sites in your VPN app’s included apps. Connect your approved VPN, then open Shield → VPN and network → Selected sites in the matching Reddy browser. This app provides no gateway.");
            retry.setVisibility(View.GONE);
            return;
        }
        connectivity.registerDefaultNetworkCallback(listener,handler);
        watching=true;
        open();
    }
    private void open(){
        if(initial==null || page!=null)return;
        route=active();
        if(route==null){interrupt();return;}
        permitted=route;
        since=SystemClock.elapsedRealtime();
        int uid=android.os.Process.myUid();
        rx=TrafficStats.getUidRxBytes(uid);tx=TrafficStats.getUidTxBytes(uid);
        retry.setVisibility(View.GONE);
        page=new WebView(this);
        page.setSaveEnabled(false);
        WebSettings s=page.getSettings();
        s.setAllowFileAccess(false);s.setAllowContentAccess(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setSafeBrowsingEnabled(true);
        s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);
        s.setSupportMultipleWindows(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(page,false);
        page.setWebChromeClient(new WebChromeClient());
        page.setDownloadListener((url,ua,cd,mime,size)->Toast.makeText(this,"Downloads are disabled in Sites",Toast.LENGTH_SHORT).show());
        page.setWebViewClient(new WebViewClient(){
            @Override public WebResourceResponse shouldInterceptRequest(WebView w,WebResourceRequest r){
                Network n=permitted;
                if(n!=null && n.equals(active()) && "https".equals(r.getUrl().getScheme()))return null;
                return new WebResourceResponse("text/plain","UTF-8",new ByteArrayInputStream(new byte[0]));
            }
            @Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){
                return !Navigation.allowed(r.getUrl().toString()) || route==null || !route.equals(active());
            }
            @Override public void onPageStarted(WebView w,String url,android.graphics.Bitmap icon){
                if(w!=page)return;
                if(!Navigation.allowed(url) || route==null || !route.equals(active())){interrupt();return;}
                status.setText(Navigation.origin(url));
            }
        });
        root.addView(page,new LinearLayout.LayoutParams(-1,0,1));
        status.setText(Navigation.origin(initial));
        page.loadUrl(initial);
        tick.run();
    }
    private final Runnable tick=new Runnable(){
        public void run(){
            if(route==null)return;
            if(!route.equals(active())){interrupt();return;}
            int uid=android.os.Process.myUid();
            long down=TrafficStats.getUidRxBytes(uid),up=TrafficStats.getUidTxBytes(uid);
            String bytes=rx>=0 && tx>=0 && down>=rx && up>=tx
                ?android.text.format.Formatter.formatFileSize(SitesActivity.this,down-rx+up-tx):"Unknown";
            detail.setText("VPN detected · "+(SystemClock.elapsedRealtime()-since)/1000+" s · Sites traffic "+bytes);
            handler.postDelayed(this,2000);
        }
    };
    private void interrupt(){
        dispose();
        status.setText("Site paused");
        detail.setText("A validated VPN for Reddy Sites is missing or changed. Check your VPN app. Retry opens the original link again. Unsaved work may be lost.");
        retry.setVisibility(View.VISIBLE);
    }
    private void dispose(){
        permitted=null;route=null;
        handler.removeCallbacks(tick);
        if(page!=null){
            WebView old=page;page=null;
            old.stopLoading();root.removeView(old);old.destroy();
        }
    }
    @Override protected void onResume(){
        super.onResume();
        if(route!=null && !route.equals(active()))interrupt();
        if(page!=null)page.onResume();
    }
    @Override protected void onPause(){
        if(page!=null)page.onPause();
        super.onPause();
    }
    @Override public void onBackPressed(){
        if(page!=null && page.canGoBack())page.goBack();
        else finish();
    }
    @Override protected void onDestroy(){
        if(watching)connectivity.unregisterNetworkCallback(listener);
        dispose();
        super.onDestroy();
    }
}
