package com.profess0rpay.companion.sync;

import android.content.Context;
import android.util.Log;

import androidx.work.BackoffPolicy;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.Operation;
import androidx.work.OutOfQuotaPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import com.profess0rpay.companion.util.PrefManager;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public final class SyncScheduler {
    static final String LOG_TAG = "PaymentSmsSync";
    private static final String UPLOAD = "payment-outbox-upload";
    private static final String RECOVERY = "payment-sync-recovery";
    private static final String TAG = "payment-sync";

    private SyncScheduler() {}

    private static Constraints network() {
        return new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build();
    }

    private static boolean canCapture(PrefManager prefs, String sender, String body) {
        return prefs.isLoggedIn() && prefs.isServiceEnabled()
                && prefs.isSenderActive(sender) && MessageRules.accepts(body);
    }

    private static synchronized String save(Context app, String owner, String portal, String sender,
                                            String body, String sim, String source, long received) {
        try (Outbox outbox = new Outbox(app)) {
            if (outbox.existsRecently(owner, body, received)) return null;
            String id = outbox.add(owner, portal, sender, body.trim(), sim, source, received);
            Log.i(LOG_TAG, "SMS saved id=" + id);
            return id;
        }
    }

    public static void capture(Context context, String sender, String body, String sim,
                               String source, long received, Runnable done) {
        Context app = context.getApplicationContext();
        PrefManager prefs = new PrefManager(app);
        if (!canCapture(prefs, sender, body)) {
            if (done != null) done.run();
            return;
        }

        String[] session = prefs.connectionSnapshot();
        String owner = SyncState.owner(session);
        Outbox.IO.execute(() -> {
            String id = null;
            try {
                id = save(app, owner, session[0], sender, body, sim, source, received);
                if (id == null || "unknown".equals(sim)) return;
                // A fresh receipt can upload while a previous request is waiting for backoff.
                enqueue(app, UPLOAD + "-" + id, true).getResult().get(2, TimeUnit.SECONDS);
                try (Outbox outbox = new Outbox(app)) {
                    outbox.enqueued(id, owner);
                }
                Log.i(LOG_TAG, "Upload enqueued id=" + id);
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
                schedulingPending(app, owner, id);
            } catch (ExecutionException | TimeoutException error) {
                schedulingPending(app, owner, id);
            } catch (RuntimeException error) {
                if (id != null) schedulingPending(app, owner, id);
                else SyncState.error(app, owner, "Could not save message. Check available phone storage.", false);
            } finally {
                if (done != null) done.run();
            }
        });
    }

    static boolean captureFromInbox(Context app, String[] session, String sender, String body, String sim, long received) {
        return save(app, SyncState.owner(session), session[0], sender, body, sim, "sms", received) != null;
    }

    private static void schedulingPending(Context context, String owner, String id) {
        Log.w(LOG_TAG, "Upload enqueue unconfirmed id=" + id);
        SyncState.error(context, owner, "Message saved. Background sync will resume on recovery.", false);
    }

    public static void start(Context context) {
        PrefManager prefs = new PrefManager(context);
        if (!prefs.isLoggedIn() || !prefs.isServiceEnabled()) return;
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(RECOVERY, ExistingPeriodicWorkPolicy.KEEP,
                new PeriodicWorkRequest.Builder(SyncWorker.Recovery.class, 15, TimeUnit.MINUTES)
                        .setConstraints(network()).addTag(TAG).build());
        kick(context, false);
    }

    public static void kick(Context context, boolean immediately) {
        Context app = context.getApplicationContext();
        PrefManager prefs = new PrefManager(app);
        if (!prefs.isLoggedIn() || !prefs.isServiceEnabled() || SyncState.reconnect(app)) return;
        enqueue(app, immediately ? UPLOAD + "-recovery" : UPLOAD, immediately);
    }

    private static Operation enqueue(Context app, String name, boolean immediately) {
        OneTimeWorkRequest.Builder builder = new OneTimeWorkRequest.Builder(SyncWorker.class)
                .setConstraints(network())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
                .addTag(TAG);
        if (immediately) builder.setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST);
        return WorkManager.getInstance(app).enqueueUniqueWork(name, ExistingWorkPolicy.KEEP, builder.build());
    }

    public static void stop(Context context) {
        WorkManager.getInstance(context).cancelAllWorkByTag(TAG);
    }
}
