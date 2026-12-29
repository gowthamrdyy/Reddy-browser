package org.reddybrowser.mobile;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.*;
import android.provider.Settings;
import android.widget.Toast;

/** Read the app's default network locally. Only the user can start a VPN. */
final class NetworkTools {
    private static final String WARP = "com.cloudflare.onedotonedotonedotone";

    static String status(Activity activity) {
        try {
            ConnectivityManager cm = activity.getSystemService(ConnectivityManager.class);
            Network active = cm.getActiveNetwork();
            if (active==null) return "Offline · Network settings";
            NetworkCapabilities caps = cm.getNetworkCapabilities(active);
            if (caps==null) return "Network status unavailable";
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return "VPN detected · Check settings";
            return "No VPN detected · Check settings";
        } catch (SecurityException denied) { return "Network settings"; }
    }

    static void settings(Activity activity) {
        open(activity,new Intent(Settings.ACTION_VPN_SETTINGS));
    }

    static void warp(Activity activity) {
        Intent app = activity.getPackageManager().getLaunchIntentForPackage(WARP);
        Intent target = app!=null ? app : new Intent(Intent.ACTION_VIEW,
            Uri.parse("https://play.google.com/store/apps/details?id="+WARP));
        new AlertDialog.Builder(activity,android.R.style.Theme_Material_Light_Dialog_Alert)
            .setTitle("Cloudflare WARP")
            .setMessage("WARP is a separate app. It can route device traffic through Cloudflare with your approval. DNS only changes name resolution. Check the WARP app for connection status and follow your network rules.")
            .setNegativeButton("Cancel",null)
            .setPositiveButton(app==null ? "View on Google Play" : "Open WARP",(d,i) -> open(activity,target)).show();
    }

    private static void open(Activity activity,Intent target) {
        try { activity.startActivity(target); }
        catch (android.content.ActivityNotFoundException | SecurityException unavailable) {
            Toast.makeText(activity,"Open the app or network settings manually.",Toast.LENGTH_SHORT).show();
        }
    }
}
