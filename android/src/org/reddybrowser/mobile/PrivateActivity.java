package org.reddybrowser.mobile;

import android.content.Intent;
import android.os.Process;

/** This non-exported activity is the sole component in the :private process. */
public final class PrivateActivity extends MainActivity {
    @Override protected void onDestroy() {
        boolean end = isFinishing() && ((ProfileApp)getApplication()).profile==Profile.PRIVATE;
        super.onDestroy();
        if (end) {
            // A process cannot change WebView directories once initialized.
            sendBroadcast(new Intent(this,PrivateCleanup.class));
            Process.killProcess(Process.myPid());
        }
    }
}
