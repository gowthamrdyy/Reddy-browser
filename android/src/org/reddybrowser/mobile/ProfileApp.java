package org.reddybrowser.mobile;

import android.app.Application;
import android.os.Build;
import android.webkit.WebView;

/** Configure WebView once, before any activity or other android.webkit call. */
public final class ProfileApp extends Application {
    private PrivateStore session;
    Profile profile = Profile.PERSONAL;

    @Override public void onCreate() {
        super.onCreate();
        if (Build.VERSION.SDK_INT >= 28) {
            profile = Profile.forProcess(getPackageName(),getProcessName());
            if (profile==Profile.PRIVATE) {
                try {
                    session = new PrivateStore(getFilesDir());
                } catch (java.io.IOException failure) {
                    throw new IllegalStateException("Cannot allocate a private WebView session",failure);
                }
                WebView.setDataDirectorySuffix(session.suffix);
            } else {
                if (profile != Profile.PERSONAL) WebView.setDataDirectorySuffix(profile.key);
                PrivateCleanup.clean(this,null);
            }
        }
    }
}
