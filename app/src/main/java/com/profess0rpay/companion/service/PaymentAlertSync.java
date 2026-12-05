package com.profess0rpay.companion.service;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.work.Constraints;
import androidx.work.Data;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.google.android.gms.tasks.Tasks;
import com.google.firebase.messaging.FirebaseMessaging;
import com.profess0rpay.companion.network.PendingPaymentsClient;
import com.profess0rpay.companion.util.PrefManager;

import org.json.JSONObject;

import java.util.concurrent.TimeUnit;

public final class PaymentAlertSync extends Worker {
    private static final String STORE = "payment_alert_settings";
    private static final String QUEUE = "payment-alert-registration";
    private static final String ENABLED = "enabled";
    private static final String AMOUNT = "show_amount";
    private static final String GENERATION = "generation";
    private static final String STATE = "sync_state";

    public PaymentAlertSync(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    private static SharedPreferences store(Context context) {
        return context.getSharedPreferences(STORE, Context.MODE_PRIVATE);
    }

    public static boolean enabled(Context context) { return store(context).getBoolean(ENABLED, true); }
    public static boolean showAmount(Context context) { return store(context).getBoolean(AMOUNT, true); }
    public static String state(Context context) { return store(context).getString(STATE, enabled(context) && PaymentAlertService.canShow(context) ? "on" : ""); }

    public static void enableDefault(Context context) {
        SharedPreferences settings = store(context);
        boolean canNotify = PaymentAlertService.canShow(context);
        settings.edit()
                .putBoolean(ENABLED, true)
                .putBoolean(AMOUNT, true)
                .putInt(GENERATION, settings.getInt(GENERATION, 0) + 1)
                .putString(STATE, canNotify ? "on" : "off")
                .apply();
        try { FirebaseMessaging.getInstance().setAutoInitEnabled(true); } catch (Exception ignored) { }
        schedule(context);
    }

    public static void set(Context context, boolean enabled, boolean showAmount) {
        SharedPreferences settings = store(context);
        boolean active = enabled && PaymentAlertService.canShow(context);
        settings.edit().putBoolean(ENABLED, enabled).putBoolean(AMOUNT, enabled && showAmount)
                .putInt(GENERATION, settings.getInt(GENERATION, 0) + 1)
                .putString(STATE, active ? "on" : (enabled ? "syncing" : "off")).apply();
        if (!enabled) PaymentAlertService.clearVisible(context);
        try { FirebaseMessaging.getInstance().setAutoInitEnabled(enabled); } catch (Exception ignored) { }
        schedule(context);
    }

    public static void observe(Context context, androidx.lifecycle.LifecycleOwner owner,
            androidx.lifecycle.Observer<? super java.util.List<androidx.work.WorkInfo>> observer) {
        WorkManager.getInstance(context).getWorkInfosForUniqueWorkLiveData(QUEUE).observe(owner, observer);
    }

    public static void schedule(Context context) {
        Context app = context.getApplicationContext();
        OneTimeWorkRequest work = new OneTimeWorkRequest.Builder(PaymentAlertSync.class)
                .setInputData(new Data.Builder().putInt(GENERATION, store(app).getInt(GENERATION, 0)).build())
                .setConstraints(new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build();
        WorkManager.getInstance(app).enqueueUniqueWork(QUEUE, ExistingWorkPolicy.APPEND_OR_REPLACE, work);
    }

    public static void detach(Context context, PrefManager prefs) {
        Context app = context.getApplicationContext();
        try {
            PendingPaymentsClient client = new PendingPaymentsClient(prefs);
            client.disableAlerts();
        } catch (IllegalArgumentException ignored) { }
        SharedPreferences settings = store(app);
        settings.edit().putBoolean(ENABLED, false).putBoolean(AMOUNT, false).remove(STATE)
                .putInt(GENERATION, settings.getInt(GENERATION, 0) + 1).apply();
        WorkManager.getInstance(app).cancelUniqueWork(QUEUE);
        FirebaseMessaging.getInstance().setAutoInitEnabled(false);
        PaymentAlertService.clearVisible(app);
    }

    @NonNull
    @Override
    public Result doWork() {
        Context context = getApplicationContext();
        SharedPreferences settings = store(context);
        int generation = getInputData().getInt(GENERATION, 0);
        if (generation != settings.getInt(GENERATION, 0)) return Result.success();

        PrefManager prefs = new PrefManager(context);
        if (!prefs.isLoggedIn()) return Result.success();
        JSONObject response;
        try {
            PendingPaymentsClient client = new PendingPaymentsClient(prefs);
            String token = "";
            if (enabled(context) && PaymentAlertService.canShow(context)) {
                token = Tasks.await(FirebaseMessaging.getInstance().getToken(), 10, TimeUnit.SECONDS);
            }
            response = client.syncAlerts(token, showAmount(context));
        } catch (Exception error) {
            response = new JSONObject();
        }
        if (generation != settings.getInt(GENERATION, 0)) return Result.success();
        if (response.optBoolean("status")) {
            settings.edit().putString(STATE, enabled(context) && PaymentAlertService.canShow(context) ? "on" : "off").apply();
            return Result.success();
        }
        String code = response.optString("code");
        if ("PAIR_REQUIRED".equals(code) || "FORBIDDEN".equals(code)) {
            settings.edit().putString(STATE, code).apply();
            return Result.success();
        }
        // Self-hosted background polling handles alerts even when Firebase FCM is not configured.
        if (enabled(context) && PaymentAlertService.canShow(context)) {
            settings.edit().putString(STATE, "on").apply();
            return Result.success();
        }
        settings.edit().putString(STATE, "off").apply();
        return Result.success();
    }
}
