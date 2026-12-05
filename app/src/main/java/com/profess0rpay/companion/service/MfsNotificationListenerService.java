package com.profess0rpay.companion.service;

import android.app.Notification;
import android.content.ComponentName;
import android.os.Build;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import com.profess0rpay.companion.sync.MessageRules;
import com.profess0rpay.companion.sync.SmsInboxScanner;
import com.profess0rpay.companion.sync.SyncScheduler;
import com.profess0rpay.companion.util.PrefManager;
import com.profess0rpay.companion.util.SimDetector;

public class MfsNotificationListenerService extends NotificationListenerService {
    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        SyncScheduler.start(this);
        SmsInboxScanner.scanAsync(this);
    }

    @Override
    public void onListenerDisconnected() {
        super.onListenerDisconnected();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            try {
                requestRebind(new ComponentName(this, MfsNotificationListenerService.class));
            } catch (RuntimeException ignored) { }
        }
    }

    @Override
    public void onNotificationPosted(StatusBarNotification posted) {
        if (posted == null) return;
        PrefManager p = new PrefManager(this);
        if (!p.isLoggedIn() || !p.isServiceEnabled()) return;
        Notification notification = posted.getNotification();
        if (notification == null || (notification.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
        Bundle extras = notification.extras;
        if (extras == null) return;

        String pkg = posted.getPackageName();
        CharSequence title = extras.getCharSequence(Notification.EXTRA_TITLE, "");
        String extractedText = extractNotificationText(extras);

        // Layer 1A: SMS messaging app notification (wakes app even days after Recents swipe!)
        if (p.isSmsEnabled() && MessageRules.isSmsAppPackage(pkg)) {
            final String notifSender = title != null ? title.toString().trim() : "";
            final String notifBody = extractedText != null ? extractedText.trim() : "";
            final long postTime = posted.getPostTime();
            // Wait 450ms for Android to commit the SMS row to content://sms/inbox (for exact SIM 1/2 slot),
            // and fall back directly to notification text if inbox query returns 0.
            SmsInboxScanner.scanDelayed(this, 450L, () -> {
                if (!notifSender.isEmpty() && !notifBody.isEmpty() && p.isSenderActive(notifSender) && MessageRules.accepts(notifBody)) {
                    String sim = SimDetector.detectSimSlot(MfsNotificationListenerService.this, null);
                    SyncScheduler.capture(MfsNotificationListenerService.this, notifSender, notifBody, sim, "sms_notif", postTime, null);
                }
            });
            return;
        }

        // Layer 1B: Direct MFS / Bank app notifications
        if (!p.isNotificationListenerEnabled()) return;
        String sender = MessageRules.notificationSender(pkg);
        if (sender == null || !p.isSenderActive(sender)) return;
        if (extractedText == null || extractedText.trim().isEmpty()) return;
        String sim = SimDetector.detectSimSlot(this, null);
        SyncScheduler.capture(this, sender, title + "\n" + extractedText, sim, "notification", posted.getPostTime(), null);
    }

    private static String extractNotificationText(Bundle extras) {
        if (extras == null) return "";
        // 1. Android MessagingStyle (used by Google Messages / Samsung Messages for multi-line & threaded SMS)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            android.os.Parcelable[] messages = extras.getParcelableArray(Notification.EXTRA_MESSAGES);
            if (messages != null && messages.length > 0) {
                android.os.Parcelable last = messages[messages.length - 1];
                if (last instanceof Bundle) {
                    CharSequence msgText = ((Bundle) last).getCharSequence("text");
                    if (msgText != null && msgText.length() > 0) {
                        return msgText.toString();
                    }
                }
            }
        }
        // 2. BigTextStyle
        CharSequence large = extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
        if (large != null && large.length() > 0) return large.toString();
        // 3. InboxStyle lines
        CharSequence[] lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
        if (lines != null && lines.length > 0) {
            StringBuilder sb = new StringBuilder();
            for (CharSequence line : lines) {
                if (line != null && line.length() > 0) {
                    if (sb.length() > 0) sb.append('\n');
                    sb.append(line);
                }
            }
            if (sb.length() > 0) return sb.toString();
        }
        // 4. Standard text
        CharSequence text = extras.getCharSequence(Notification.EXTRA_TEXT);
        return text != null ? text.toString() : "";
    }
}
