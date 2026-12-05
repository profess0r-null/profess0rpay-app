package com.profess0rpay.companion.service;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import com.profess0rpay.companion.Profess0rPayApp;
import com.profess0rpay.companion.R;
import com.profess0rpay.companion.activity.MainActivity;
import com.profess0rpay.companion.util.PrefManager;

public class Profess0rPayService extends Service {

    private static final String TAG = "Profess0rPayService";
    private static final int NOTIFICATION_ID = 1001;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final java.util.concurrent.atomic.AtomicBoolean alertPollInFlight = new java.util.concurrent.atomic.AtomicBoolean(false);
    private PrefManager prefManager;
    private android.database.ContentObserver smsInboxObserver;

    @Override
    public void onCreate() {
        super.onCreate();
        prefManager = new PrefManager(this);
        registerSmsInboxObserver();
    }

    private void registerSmsInboxObserver() {
        if (smsInboxObserver != null) return;
        if (androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.READ_SMS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) return;
        com.profess0rpay.companion.sync.SmsInboxScanner.scanAsync(this);
        smsInboxObserver = new android.database.ContentObserver(handler) {
            @Override
            public void onChange(boolean selfChange) {
                super.onChange(selfChange);
                com.profess0rpay.companion.sync.SmsInboxScanner.scanAsync(Profess0rPayService.this);
            }
        };
        try {
            getContentResolver().registerContentObserver(android.net.Uri.parse("content://sms"), true, smsInboxObserver);
        } catch (RuntimeException e) {
            Log.e(TAG, "Could not register SMS inbox observer", e);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (!prefManager.isLoggedIn() || !prefManager.isServiceEnabled()) {
            stopSelf();
            return START_NOT_STICKY;
        }

        try { startForegroundNotification(); } catch (RuntimeException error) { stopSelf(); return START_NOT_STICKY; }
        com.profess0rpay.companion.sync.SyncScheduler.start(this);
        handler.removeCallbacks(heartbeatRunnable);
        handler.post(heartbeatRunnable);
        handler.removeCallbacks(paymentAlertPollRunnable);
        handler.postDelayed(paymentAlertPollRunnable, 4000);
        return START_STICKY;
    }

    private long nextAlertPollDelayMs(boolean hadError) {
        if (hadError) return 60_000L;
        try {
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            if (pm != null) {
                boolean powerSave = Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP && pm.isPowerSaveMode();
                boolean interactive = Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT_WATCH ? pm.isInteractive() : pm.isScreenOn();
                if (powerSave || !interactive) return 35_000L;
            }
        } catch (Exception ignored) { }
        return 15_000L;
    }

    private boolean isNetworkAvailable() {
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return true;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                android.net.Network active = cm.getActiveNetwork();
                if (active == null) return false;
                android.net.NetworkCapabilities caps = cm.getNetworkCapabilities(active);
                return caps != null && caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET);
            }
            android.net.NetworkInfo info = cm.getActiveNetworkInfo();
            return info != null && info.isConnected();
        } catch (Exception ignored) {
            return true;
        }
    }

    private final Runnable paymentAlertPollRunnable = new Runnable() {
        @Override
        public void run() {
            if (prefManager == null || !prefManager.isLoggedIn() || !prefManager.isServiceEnabled()) return;
            if (!PaymentAlertSync.enabled(Profess0rPayService.this) || !PaymentAlertService.canShow(Profess0rPayService.this)) {
                handler.postDelayed(this, 30_000L);
                return;
            }
            if (!isNetworkAvailable()) {
                handler.postDelayed(this, 35_000L);
                return;
            }
            if (!alertPollInFlight.compareAndSet(false, true)) {
                handler.postDelayed(this, 20_000L);
                return;
            }
            try {
                final String portalKey = prefManager.getBaseUrl() + "|" + prefManager.getAdminPath();
                com.profess0rpay.companion.network.PendingPaymentsClient client =
                        new com.profess0rpay.companion.network.PendingPaymentsClient(prefManager);
                client.load(1, "pending", "", result -> {
                    alertPollInFlight.set(false);
                    boolean ok = result != null && (result.optBoolean("status", false)
                            || "true".equalsIgnoreCase(result.optString("status", "")));
                    if (ok) {
                        org.json.JSONArray payments = result.optJSONArray("payments");
                        if (payments != null) {
                            PaymentAlertService.processPolledPending(
                                    Profess0rPayService.this,
                                    portalKey,
                                    payments,
                                    PaymentAlertSync.showAmount(Profess0rPayService.this)
                            );
                        }
                    }
                    if (prefManager != null && prefManager.isLoggedIn() && prefManager.isServiceEnabled()) {
                        handler.postDelayed(paymentAlertPollRunnable, nextAlertPollDelayMs(!ok));
                    }
                });
            } catch (Exception e) {
                alertPollInFlight.set(false);
                handler.postDelayed(this, nextAlertPollDelayMs(true));
            }
        }
    };

    private Runnable heartbeatRunnable = new Runnable() {
        @Override
        public void run() {
            if (prefManager != null && prefManager.isLoggedIn() && prefManager.isServiceEnabled()) {
                try {
                    com.profess0rpay.companion.network.ApiClient.getInstance(Profess0rPayService.this).sendHeartbeat(
                            prefManager.getBaseUrl(),
                            prefManager.getAdminPath(),
                            prefManager.getToken()
                    );
                } catch (Exception e) {
                    Log.e(TAG, "Heartbeat error", e);
                }
                // Send heartbeat every 15 minutes
                handler.postDelayed(this, 5 * 60 * 1000);
            }
        }
    };

    private void startForegroundNotification() {
        Intent notificationIntent = new Intent(this, MainActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                this,
                0,
                notificationIntent,
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0
        );

        Notification notification = new NotificationCompat.Builder(this, Profess0rPayApp.CHANNEL_ID)
                .setContentTitle("Profess0rPay Sync Active")
                .setContentText("Payment receipts are saved and synced when online")
                .setSmallIcon(R.drawable.ic_profess0rpay_logo)
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build();

        androidx.core.app.ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                        ? android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                        : 0
        );
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(heartbeatRunnable);
        handler.removeCallbacks(paymentAlertPollRunnable);
        if (smsInboxObserver != null) {
            try { getContentResolver().unregisterContentObserver(smsInboxObserver); } catch (Exception ignored) { }
            smsInboxObserver = null;
        }
    }

    public void onTimeout(int startId, int fgsType) { stopSelf(); }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
