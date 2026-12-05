package com.profess0rpay.companion.network;

import android.os.Handler;
import android.os.Looper;

import com.profess0rpay.companion.util.PrefManager;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class PendingPaymentsClient {
    public interface Callback {
        void onResult(JSONObject result);
    }

    private static final ExecutorService NETWORK = Executors.newFixedThreadPool(2);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private final String endpoint;
    private final String token;

    public PendingPaymentsClient(PrefManager prefs) {
        PortalAddress portal = PortalAddress.parse(prefs.getBaseUrl(), prefs.getAdminPath());
        if (!portal.baseUrl.startsWith("https://")) {
            throw new IllegalArgumentException("Payment review requires a secure portal connection.");
        }
        endpoint = portal.endpoint();
        token = prefs.getToken();
    }

    public void count(Callback callback) {
        request("pending-payment-count", "", callback);
    }

    public void load(int page, Callback callback) {
        request("pending-payments", "&page=" + page, callback);
    }

    public void load(int page, String filter, String search, Callback callback) {
        request("pending-payments", "&page=" + page + "&filter=" + encode(filter) + "&search=" + encode(search), callback);
    }

    public void summary(Callback callback) {
        request("payment-summary", "", callback);
    }

    public void detail(String reference, Callback callback) {
        request("payment-detail", "&ref=" + encode(reference), callback);
    }

    public void decide(String reference, String decision, Callback callback) {
        request("pending-payment-decision", "&ref=" + encode(reference) + "&decision=" + encode(decision), callback);
    }

    public void loadAlert(String event, Callback callback) {
        request("payment-push-detail", "&event_id=" + encode(event), callback);
    }

    public JSONObject alertSummary(String event) {
        return send(form("payment-push-summary", "&event_id=" + encode(event)), 1200, 1800);
    }

    public JSONObject syncAlerts(String registration, boolean showAmount) {
        String action = registration.isEmpty() ? "payment-push-disable" : "payment-push-enable";
        return send(form(action, "&registration=" + encode(registration) + "&show_amount=" + (showAmount ? "1" : "0")), 8000, 10000);
    }

    public void disableAlerts() {
        request("payment-push-disable", "", result -> { });
    }

    private String form(String action, String params) {
        return "action-companion=" + encode(action) + "&token=" + encode(token) + params;
    }

    private void request(String action, String params, Callback callback) {
        NETWORK.execute(() -> {
            JSONObject result = send(form(action, params), 12000, 25000);
            MAIN.post(() -> callback.onResult(result));
        });
    }

    private JSONObject send(String form, int connectTimeout, int readTimeout) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(endpoint).openConnection();
            connection.setInstanceFollowRedirects(false);
            connection.setUseCaches(false);
            connection.setConnectTimeout(connectTimeout);
            connection.setReadTimeout(readTimeout);
            connection.setRequestMethod("POST");
            connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8");
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("User-Agent", "Profess0rPay-Companion/" + com.profess0rpay.companion.BuildConfig.VERSION_NAME);
            connection.setDoOutput(true);
            byte[] bytes = form.getBytes(StandardCharsets.UTF_8);
            connection.setFixedLengthStreamingMode(bytes.length);
            try (OutputStream body = connection.getOutputStream()) {
                body.write(bytes);
            }
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) return new JSONObject();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                    connection.getInputStream(), StandardCharsets.UTF_8))) {
                StringBuilder response = new StringBuilder();
                char[] buffer = new char[2048];
                int read;
                while ((read = reader.read(buffer)) != -1) {
                    response.append(buffer, 0, read);
                    if (response.length() > 1_000_000) return new JSONObject();
                }
                return new JSONObject(response.toString());
            }
        } catch (Exception error) {
            return new JSONObject();
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static String encode(String value) {
        try {
            return URLEncoder.encode(value, "UTF-8");
        } catch (java.io.UnsupportedEncodingException impossible) {
            throw new AssertionError(impossible);
        }
    }
}
