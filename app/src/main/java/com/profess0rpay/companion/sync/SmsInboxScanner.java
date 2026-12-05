package com.profess0rpay.companion.sync;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;

import androidx.core.content.ContextCompat;

import com.profess0rpay.companion.util.PrefManager;
import com.profess0rpay.companion.util.SimDetector;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Persistent SMS inbox scanner backed by SharedPreferences (last_seen_sms_id).
 * Survives process kills, Recents swipes, and reboots so missed SMS are always recovered.
 */
public final class SmsInboxScanner {
    private static final String TAG = "SmsInboxScanner";
    private static final String PREF_NAME = "profess0rpay_prefs";
    private static final String KEY_LAST_SMS_ID = "last_seen_sms_id_v1";
    private static final long MAX_LOOKBACK_MS = 7L * 24 * 60 * 60 * 1000L; // 7 days
    private static final ExecutorService SCAN_IO = Executors.newSingleThreadExecutor();

    private SmsInboxScanner() {}

    public static void scanAsync(Context context) {
        final Context app = context.getApplicationContext();
        SCAN_IO.execute(() -> scanNow(app));
    }

    public static void scanDelayed(Context context, long delayMs, Runnable onCompleteWithZeroCaptured) {
        final Context app = context.getApplicationContext();
        SCAN_IO.execute(() -> {
            if (delayMs > 0) {
                try { Thread.sleep(delayMs); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
            }
            int captured = scanNow(app);
            if (captured == 0 && onCompleteWithZeroCaptured != null) {
                onCompleteWithZeroCaptured.run();
            }
        });
    }

    public static synchronized int scanNow(Context context) {
        Context app = context.getApplicationContext();
        PrefManager prefs = new PrefManager(app);
        if (!prefs.isLoggedIn() || !prefs.isServiceEnabled() || !prefs.isSmsEnabled()) return 0;
        if (ContextCompat.checkSelfPermission(app, Manifest.permission.READ_SMS) != PackageManager.PERMISSION_GRANTED) return 0;

        SharedPreferences sp = app.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        long lastId = sp.getLong(KEY_LAST_SMS_ID, -1L);
        if (lastId < 0) {
            long latest = queryLatestInboxId(app);
            sp.edit().putLong(KEY_LAST_SMS_ID, latest).apply();
            return 0;
        }

        long minTime = System.currentTimeMillis() - MAX_LOOKBACK_MS;
        long recentOverlap = System.currentTimeMillis() - (2L * 60 * 60 * 1000L); // 2-hour safety overlap
        long maxSeen = lastId;
        int captured = 0;
        String[] session = prefs.connectionSnapshot();

        try (Cursor c = app.getContentResolver().query(
                Uri.parse("content://sms/inbox"),
                null,
                "(_id > ? AND date >= ?) OR date >= ?",
                new String[]{Long.toString(lastId), Long.toString(minTime), Long.toString(recentOverlap)},
                "_id ASC")) {
            if (c == null) return 0;
            int idCol = c.getColumnIndex("_id");
            int addrCol = c.getColumnIndex("address");
            int bodyCol = c.getColumnIndex("body");
            int dateCol = c.getColumnIndex("date");
            int subCol = c.getColumnIndex("sub_id");
            while (c.moveToNext()) {
                long id = idCol >= 0 ? c.getLong(idCol) : 0;
                String address = addrCol >= 0 ? c.getString(addrCol) : null;
                String body = bodyCol >= 0 ? c.getString(bodyCol) : null;
                long date = dateCol >= 0 ? c.getLong(dateCol) : System.currentTimeMillis();
                String sender = address == null ? "" : address.trim();
                if (!sender.isEmpty() && body != null && prefs.isSenderActive(sender) && MessageRules.accepts(body)) {
                    Bundle simExtras = new Bundle();
                    if (subCol >= 0 && !c.isNull(subCol)) {
                        simExtras.putInt("subscription", c.getInt(subCol));
                    }
                    String sim = SimDetector.detectSimSlot(app, simExtras);
                    if (SyncScheduler.captureFromInbox(app, session, sender, body, sim, date)) captured++;
                }
                maxSeen = Math.max(maxSeen, id);
            }
        } catch (Exception e) {
            Log.w(TAG, "Inbox scan deferred: " + e.getClass().getSimpleName());
        }

        if (maxSeen > lastId) {
            sp.edit().putLong(KEY_LAST_SMS_ID, maxSeen).apply();
        }
        // The inbox cursor advances only after rows have been saved to the outbox.
        if (captured > 0) SyncScheduler.kick(app, true);
        return captured;
    }

    private static long queryLatestInboxId(Context app) {
        try (Cursor c = app.getContentResolver().query(
                Uri.parse("content://sms/inbox"),
                new String[]{"_id"}, null, null, "_id DESC LIMIT 1")) {
            if (c != null && c.moveToFirst()) return c.getLong(0);
        } catch (Exception ignored) {}
        return 0L;
    }
}
