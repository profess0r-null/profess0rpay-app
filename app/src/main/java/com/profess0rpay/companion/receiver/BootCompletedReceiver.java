package com.profess0rpay.companion.receiver;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import com.profess0rpay.companion.service.Profess0rPayService;
import com.profess0rpay.companion.sync.SyncScheduler;
import com.profess0rpay.companion.util.PrefManager;

public class BootCompletedReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action)
                || "android.intent.action.QUICKBOOT_POWERON".equals(action)
                || "com.htc.intent.action.QUICKBOOT_POWERON".equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {

            PrefManager prefManager = new PrefManager(context);
            if (prefManager.isLoggedIn() && prefManager.isServiceEnabled()) {
                SyncScheduler.start(context);
                if (Build.VERSION.SDK_INT < 35) {
                    try {
                        androidx.core.content.ContextCompat.startForegroundService(context, new Intent(context, Profess0rPayService.class));
                    } catch (RuntimeException ignored) { }
                }
            }
        }
    }
}
