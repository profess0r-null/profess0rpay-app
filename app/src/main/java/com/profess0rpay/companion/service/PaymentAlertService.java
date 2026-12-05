package com.profess0rpay.companion.service;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;
import com.profess0rpay.companion.R;
import com.profess0rpay.companion.activity.PendingPaymentsActivity;
import com.profess0rpay.companion.network.PendingPaymentsClient;
import com.profess0rpay.companion.util.PrefManager;

public final class PaymentAlertService extends FirebaseMessagingService {
    public static final String CHANNEL = "payment_alerts";
    private static final String STORE = "payment_alert_delivery";

    @Override
    public void onNewToken(String token) {
        if (PaymentAlertSync.enabled(this)) PaymentAlertSync.schedule(this);
    }

    @Override
    public void onMessageReceived(RemoteMessage message) {
        String event = message.getData().get("event_id");
        String status = message.getData().get("payment_status");
        boolean test = "test".equals(status);
        PrefManager prefs = new PrefManager(this);
        if (!"payment_alert".equals(message.getData().get("type")) || event == null || !event.matches("[1-9][0-9]{0,18}")
                || (!test && !"pending".equals(status) && !"completed".equals(status))
                || !prefs.isLoggedIn() || !PaymentAlertSync.enabled(this) || !canShow(this)) return;
        String binding = bindingFor(prefs.getToken());
        if (!binding.equals(message.getData().get("binding"))) return;

        android.content.SharedPreferences seen = getSharedPreferences(STORE, MODE_PRIVATE);
        String delivery = prefs.getBaseUrl() + "|" + prefs.getAdminPath() + "|" + event;
        if (seen.contains(delivery)) return;

        String amount = "";
        if (!test && PaymentAlertSync.showAmount(this)) {
            try {
                amount = new PendingPaymentsClient(prefs).alertSummary(event).optString("amount");
            } catch (IllegalArgumentException ignored) {
                // A prompt, private notification is still useful while the portal is unavailable.
            }
        }
        if (!PaymentAlertSync.enabled(this) || !canShow(this) || !binding.equals(bindingFor(prefs.getToken()))) return;
        if (show(event, status, amount)) {
            long now = System.currentTimeMillis();
            android.content.SharedPreferences.Editor edit = seen.edit().putLong(delivery, now);
            for (java.util.Map.Entry<String, ?> entry : seen.getAll().entrySet()) {
                if (entry.getValue() instanceof Long && now - (Long) entry.getValue() > 2 * 86400000L) {
                    edit.remove(entry.getKey());
                }
            }
            edit.apply();
        }
    }

    private static String bindingFor(String token) {
        return sha256("payment-alert|" + sha256(token));
    }

    private static String sha256(String value) {
        try {
            byte[] bytes = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                hex.append(Character.forDigit((b >>> 4) & 15, 16));
                hex.append(Character.forDigit(b & 15, 16));
            }
            return hex.toString();
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    public static void ensureChannel(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager != null) {
            NotificationChannel channel = new NotificationChannel(CHANNEL,
                    context.getString(R.string.payment_alerts_channel), NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription(context.getString(R.string.payment_alerts_description));
            channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            manager.createNotificationChannel(channel);
        }
    }

    public static boolean canShow(Context context) {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false;
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return true;
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        NotificationChannel channel = manager == null ? null : manager.getNotificationChannel(CHANNEL);
        return channel == null || channel.getImportance() != NotificationManager.IMPORTANCE_NONE;
    }

    static void clearVisible(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return;
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null) return;
        for (android.service.notification.StatusBarNotification item : manager.getActiveNotifications()) {
            String tag = item.getTag();
            if (tag != null && tag.startsWith("payment-alert:")) manager.cancel(tag, item.getId());
        }
    }

    @SuppressLint("MissingPermission") // Verified immediately before dispatch by canShow.
    private boolean show(String event, String status, String amount) {
        ensureChannel(this);
        boolean test = "test".equals(status);
        int title = test ? R.string.payment_alert_test : ("pending".equals(status)
                ? R.string.payment_alert_pending : R.string.payment_alert_received);
        Intent open = new Intent(this, PendingPaymentsActivity.class)
                .setData(Uri.parse("profess0rpay://payment-alert/" + event))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (!test) open.putExtra(PendingPaymentsActivity.EXTRA_ALERT_EVENT, event);
        PendingIntent target = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder notification = new NotificationCompat.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_payment_alert)
                .setContentTitle(getString(title))
                .setContentText(test ? getString(R.string.payment_alert_test_body)
                        : (amount.isEmpty() ? getString(R.string.payment_alert_open) : amount))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setContentIntent(target).setAutoCancel(true).setOnlyAlertOnce(true);
        try {
            NotificationManagerCompat.from(this).notify("payment-alert:" + event, 1, notification.build());
            return true;
        } catch (SecurityException ignored) {
            return false;
        }
    }

    @SuppressLint("MissingPermission") // Verified immediately before dispatch by canShow.
    public static void processPolledPending(Context context, String portalKey, org.json.JSONArray payments, boolean showAmount) {
        if (context == null || payments == null || !PaymentAlertSync.enabled(context) || !canShow(context)) return;
        android.content.SharedPreferences seen = context.getSharedPreferences(STORE, MODE_PRIVATE);
        String initKey = "poll_init|" + portalKey;
        boolean initialized = seen.getBoolean(initKey, false);
        long now = System.currentTimeMillis();
        android.content.SharedPreferences.Editor edit = seen.edit();
        boolean changed = false;

        if (!initialized) {
            // Seed existing pending items on first poll after pairing so old items never spam.
            edit.putBoolean(initKey, true);
            for (int i = 0; i < payments.length(); i++) {
                org.json.JSONObject item = payments.optJSONObject(i);
                if (item == null) continue;
                String ref = item.optString("ref", "").trim();
                if (!ref.isEmpty()) {
                    edit.putLong("poll|" + portalKey + "|" + ref, now);
                }
            }
            edit.apply();
            return;
        }

        ensureChannel(context);
        int notified = 0;
        for (int i = 0; i < payments.length(); i++) {
            org.json.JSONObject item = payments.optJSONObject(i);
            if (item == null) continue;
            String ref = item.optString("ref", "").trim();
            if (ref.isEmpty()) continue;
            String key = "poll|" + portalKey + "|" + ref;
            if (seen.contains(key)) continue;

            edit.putLong(key, now);
            changed = true;

            if (notified >= 3) continue; // Cap burst to 3 notifications at once on low-end devices.
            String amount = item.optString("amount", "").trim();
            String gateway = item.optString("gateway", "").trim();
            String body;
            if (showAmount && !amount.isEmpty()) {
                body = (!gateway.isEmpty() && !"—".equals(gateway) && !"-".equals(gateway))
                        ? (amount + " • " + gateway) : amount;
            } else {
                body = context.getString(R.string.payment_alert_open);
            }

            Intent open = new Intent(context, PendingPaymentsActivity.class)
                    .setData(Uri.parse("profess0rpay://payment-alert/poll/" + Uri.encode(ref)))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            PendingIntent target = PendingIntent.getActivity(context, ref.hashCode(), open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            NotificationCompat.Builder notification = new NotificationCompat.Builder(context, CHANNEL)
                    .setSmallIcon(R.drawable.ic_payment_alert)
                    .setContentTitle(context.getString(R.string.payment_alert_pending))
                    .setContentText(body)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setDefaults(NotificationCompat.DEFAULT_ALL)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setContentIntent(target)
                    .setAutoCancel(true)
                    .setOnlyAlertOnce(true);
            try {
                NotificationManagerCompat.from(context).notify("payment-alert:poll:" + ref, 2, notification.build());
                notified++;
            } catch (SecurityException ignored) { }
        }

        if (changed) {
            for (java.util.Map.Entry<String, ?> entry : seen.getAll().entrySet()) {
                if (entry.getValue() instanceof Long && now - (Long) entry.getValue() > 2 * 86400000L) {
                    edit.remove(entry.getKey());
                }
            }
            edit.apply();
        }
    }
}
