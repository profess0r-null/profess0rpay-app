package com.profess0rpay.companion.receiver;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Telephony;
import android.telephony.SmsMessage;
import com.profess0rpay.companion.sync.SyncScheduler;
import com.profess0rpay.companion.util.PrefManager;
import com.profess0rpay.companion.util.SimDetector;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

public class SmsBroadcastReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !Telephony.Sms.Intents.SMS_RECEIVED_ACTION.equals(intent.getAction())) return;
        PrefManager prefs = new PrefManager(context);
        if (!prefs.isLoggedIn() || !prefs.isServiceEnabled() || !prefs.isSmsEnabled()) return;
        try {
            SmsMessage[] parts = Telephony.Sms.Intents.getMessagesFromIntent(intent);
            if (parts == null || parts.length == 0) return;

            Map<String, StringBuilder> groupedBodies = new LinkedHashMap<>();
            Map<String, Long> groupedTimes = new LinkedHashMap<>();
            for (SmsMessage part : parts) {
                if (part == null) continue;
                String address = part.getDisplayOriginatingAddress();
                if (address == null) continue;
                String sender = address.trim();
                if (sender.isEmpty()) continue;
                String chunk = part.getDisplayMessageBody();
                if (chunk == null) continue;
                StringBuilder sb = groupedBodies.get(sender);
                if (sb == null) {
                    sb = new StringBuilder();
                    groupedBodies.put(sender, sb);
                }
                sb.append(chunk);
                groupedTimes.put(sender, part.getTimestampMillis());
            }
            if (groupedBodies.isEmpty()) return;

            String sim = SimDetector.detectSimSlot(context, intent.getExtras());
            PendingResult result = goAsync();
            AtomicInteger remaining = new AtomicInteger(groupedBodies.size());
            Runnable finishOne = () -> {
                if (remaining.decrementAndGet() == 0) {
                    try { result.finish(); } catch (IllegalStateException ignored) { }
                }
            };
            for (Map.Entry<String, StringBuilder> entry : groupedBodies.entrySet()) {
                String body = entry.getValue().toString();
                if (body.isEmpty()) {
                    finishOne.run();
                    continue;
                }
                Long capturedTime = groupedTimes.get(entry.getKey());
                long time = capturedTime != null ? capturedTime : System.currentTimeMillis();
                SyncScheduler.capture(context, entry.getKey(), body, sim, "sms", time, finishOne);
            }
        } catch (RuntimeException error) {
            android.util.Log.e("Profess0rPay", "Could not read incoming SMS broadcast", error);
        }
    }
}
