package org.reddybrowser.mobile;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.*;
import android.provider.Settings;
import android.widget.Toast;
import android.text.format.Formatter;

/** Observations are scoped to the app's default network. No probes or saved identifiers. */
final class NetworkTools {
    private static final String WARP = "com.cloudflare.onedotonedotonedotone";
    private static final String WG = "com.wireguard.android";

    static final class Reading {
        final String status, routes, dns;
        Reading(String status,String routes,String dns){
            this.status=status;
            this.routes=routes;
            this.dns=dns;
        }
    }

    static Reading read(Activity activity) {
        Reading unknown=new Reading("Network status unavailable","Unknown","Unknown");
        try {
            ConnectivityManager cm=activity.getSystemService(ConnectivityManager.class);
            Network active=cm.getActiveNetwork();
            if(active==null)return new Reading("Offline","Unknown","Unknown");
            NetworkCapabilities caps=cm.getNetworkCapabilities(active);
            LinkProperties link=cm.getLinkProperties(active);
            if(caps==null || !active.equals(cm.getActiveNetwork()))return unknown;
            String status=caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
                ? "VPN detected for Reddy" : "No VPN detected for Reddy";
            status+="\n"+(caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)
                ?"Network sign-in required":caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                ?"Internet validated by Android":"Internet not validated");
            if(link==null)return new Reading(status,"Unknown","Unknown");
            boolean v4=false,v6=false;
            for(RouteInfo route:link.getRoutes()){
                if(!route.isDefaultRoute())continue;
                if(route.getDestination().getAddress() instanceof java.net.Inet4Address)v4=true;
                else if(route.getDestination().getAddress() instanceof java.net.Inet6Address)v6=true;
            }
            String routes="IPv4  ·  "+(v4?"Default route":"None reported")
                +"\nIPv6  ·  "+(v6?"Default route":"None reported");
            String dns="DNS servers  ·  "+link.getDnsServers().size();
            if(android.os.Build.VERSION.SDK_INT>=28)
                dns+="\nAndroid Private DNS  ·  "+(link.isPrivateDnsActive()?"Active":"Not active");
            return new Reading(status,routes,dns);
        }catch(SecurityException denied){return unknown;}
    }

    static String appTraffic(Activity activity,long rx,long tx){
        int uid=android.os.Process.myUid();
        long down=TrafficStats.getUidRxBytes(uid),up=TrafficStats.getUidTxBytes(uid);
        if(rx<0 || tx<0 || down<rx || up<tx)return "Traffic unavailable";
        return "Received  ·  "+Formatter.formatFileSize(activity,down-rx)
            +"\nSent  ·  "+Formatter.formatFileSize(activity,up-tx);
    }

    static void settings(Activity activity) {
        open(activity,new Intent(Settings.ACTION_VPN_SETTINGS));
    }

    static void warp(Activity activity) {
        external(activity,WARP,"Cloudflare WARP",
            "WARP is a separate app. It can route device traffic through Cloudflare with your approval. DNS only changes name resolution.");
    }

    static void wireGuard(Activity activity){
        external(activity,WG,"WireGuard",
            "Use a configuration from a gateway operator you trust. Reddy supplies no gateway or keys. Manage permission, connections and removal inside WireGuard and Android settings.");
    }

    private static void external(Activity activity,String pkg,String name,String description){
        Intent app=activity.getPackageManager().getLaunchIntentForPackage(pkg);
        Intent target=app!=null?app:new Intent(Intent.ACTION_VIEW,
            Uri.parse("https://play.google.com/store/apps/details?id="+pkg));
        new AlertDialog.Builder(activity,android.R.style.Theme_Material_Light_Dialog_Alert)
            .setTitle(name)
            .setMessage(description+" A VPN operator may see destination addresses, timing and DNS requests. Use only on permitted networks.")
            .setNegativeButton("Cancel",null)
            .setPositiveButton(app==null?"View on Google Play":"Open "+name,(d,i)->open(activity,target)).show();
    }

    private static void open(Activity activity,Intent target) {
        try { activity.startActivity(target); }
        catch (android.content.ActivityNotFoundException | SecurityException unavailable) {
            Toast.makeText(activity,"Open the app or network settings manually.",Toast.LENGTH_SHORT).show();
        }
    }
}
