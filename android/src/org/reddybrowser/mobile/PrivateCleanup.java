package org.reddybrowser.mobile;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Runs in the main process. No paths or identifiers are accepted from intents. */
public final class PrivateCleanup extends BroadcastReceiver {
    static void clean(Context app, PendingResult pending) {
        new Thread(() -> {
            try {
                for (int attempt=0; attempt<12; attempt++) {
                    if (PrivateStore.sweep(app.getFilesDir(),app.getDataDir(),app.getCacheDir())) break;
                    if (pending==null) break;
                    Thread.sleep(150);
                }
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            } finally {
                if (pending!=null) pending.finish();
            }
        },"ReddyCleanup").start();
    }

    @Override public void onReceive(Context context, Intent intent) {
        clean(context.getApplicationContext(),goAsync());
    }
}
