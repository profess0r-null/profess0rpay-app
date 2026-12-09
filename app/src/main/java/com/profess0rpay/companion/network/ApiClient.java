package com.profess0rpay.companion.network;

import android.content.Context;
import android.os.Build;
import android.provider.Settings;
import android.util.Log;

import com.android.volley.AuthFailureError;
import com.android.volley.NoConnectionError;
import com.android.volley.ServerError;
import com.android.volley.TimeoutError;
import com.android.volley.NetworkError;

import com.android.volley.DefaultRetryPolicy;
import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.toolbox.StringRequest;
import com.android.volley.toolbox.Volley;
import com.profess0rpay.companion.model.AccountInfo;
import com.profess0rpay.companion.model.TransactionItem;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.Map;

public class ApiClient {

    private static final String TAG = "ApiClient";
    private static ApiClient instance;
    private final RequestQueue requestQueue;
    private final Context appContext;

    public interface ApiCallback<T> {
        void onSuccess(T result);
        void onError(String errorMessage);
    }

    private ApiClient(Context context) {
        appContext = context.getApplicationContext();
        requestQueue = Volley.newRequestQueue(appContext);
    }

    public static synchronized ApiClient getInstance(Context context) {
        if (instance == null) {
            instance = new ApiClient(context);
        }
        return instance;
    }

    private String getEndpointUrl(String baseUrl, String adminPath) {
        return PortalAddress.parse(baseUrl, adminPath).endpoint();
    }

    public void connectDevice(String baseUrl, String adminPath, String otp, ApiCallback<String> callback) {
        String url = getEndpointUrl(baseUrl, adminPath);

        StringRequest request = new StringRequest(Request.Method.POST, url,
                response -> {

                    try {
                        JSONObject json = new JSONObject(response);
                        if (json.optBoolean("status") || "true".equalsIgnoreCase(json.optString("status"))) {
                            String token = json.optString("token");
                            if (token.isEmpty()) callback.onError("The website returned no device token. Generate a new pairing key.");
                            else callback.onSuccess(token);
                        } else {
                            String message = json.optString("message", "Invalid Credentials or QR code");
                            callback.onError(message);
                        }
                    } catch (Exception e) {

                        callback.onError("The website returned an invalid response. Check the portal URL.");
                    }
                },
                error -> {
                    String errorType = error.getClass().getSimpleName();
                    String errorMsg;

                    if (error.networkResponse != null) {
                        int statusCode = error.networkResponse.statusCode;
                        String responseBody = "";
                        try { responseBody = new String(error.networkResponse.data); } catch (Exception ignored) {}
                        errorMsg = "HTTP " + statusCode + ". Check your portal URL and hosting settings.";

                    } else if (error instanceof TimeoutError) {
                        errorMsg = "[TimeoutError] Request timed out after 20s. Server may be slow or URL is wrong.";
                    } else if (error instanceof NoConnectionError) {
                        Throwable cause = error.getCause();
                        String causeMsg = cause != null ? cause.getClass().getSimpleName() + ": " + cause.getMessage() : "Unknown";
                        errorMsg = "[NoConnectionError] No network path to server. Cause: " + causeMsg;
                    } else if (error instanceof NetworkError) {
                        errorMsg = "[NetworkError] Network failed. Check Wi-Fi/Mobile data and URL.";
                    } else if (error instanceof AuthFailureError) {
                        errorMsg = "[AuthFailureError] Authentication blocked by server.";
                    } else if (error instanceof ServerError) {
                        errorMsg = "[ServerError] Server returned an error.";
                    } else {
                        errorMsg = "[" + errorType + "] " + (error.getMessage() != null ? error.getMessage() : "Unknown error");
                    }

                    callback.onError(errorMsg);
                }) {
            @Override
            protected Map<String, String> getParams() {
                Map<String, String> params = new HashMap<>();
                params.put("action-companion", "login");
                params.put("onetimepassword", otp);
                DeviceInfo.append(appContext, params);
                return params;
            }

            @Override
            public Map<String, String> getHeaders() {
                Map<String, String> headers = new HashMap<>();
                headers.put("User-Agent", "Profess0rPay-Companion/" + com.profess0rpay.companion.BuildConfig.VERSION_NAME);
                return headers;
            }
        };

        request.setRetryPolicy(new DefaultRetryPolicy(20000, 0, DefaultRetryPolicy.DEFAULT_BACKOFF_MULT));
        request.setShouldCache(false);
        requestQueue.add(request);
    }

    public void deleteSmsData(String baseUrl,String adminPath,String token,boolean stored,boolean used,boolean error,ApiCallback<Boolean> callback) {
        StringRequest request=new StringRequest(Request.Method.POST,getEndpointUrl(baseUrl,adminPath),response->{
            try { JSONObject json=new JSONObject(response);
                if("true".equalsIgnoreCase(json.optString("status")))callback.onSuccess(true);
                else callback.onError(json.optString("message","Could not delete the selected messages."));
            } catch(Exception e){callback.onError("Could not confirm deletion. Refresh history before trying again.");}
        },failure->callback.onError("Could not confirm deletion. Check your connection and refresh history.")) {
            @Override protected Map<String,String> getParams(){Map<String,String> params=new HashMap<>();params.put("action-companion","delete-sms-data");params.put("token",token);params.put("stored",stored?"yes":"no");params.put("used",used?"yes":"no");params.put("error",error?"yes":"no");return params;}
            @Override public Map<String,String> getHeaders(){Map<String,String> h=new HashMap<>();h.put("User-Agent","Profess0rPay-Companion/"+com.profess0rpay.companion.BuildConfig.VERSION_NAME);return h;}
        };
        request.setRetryPolicy(new DefaultRetryPolicy(20000,0,DefaultRetryPolicy.DEFAULT_BACKOFF_MULT));request.setShouldCache(false);requestQueue.add(request);
    }

    public void fetchAccountInfo(String baseUrl, String adminPath, String token, ApiCallback<AccountInfo> callback) {
        final String owner = com.profess0rpay.companion.sync.SyncState.owner(new String[]{baseUrl, adminPath, token});
        String url = getEndpointUrl(baseUrl, adminPath);

        StringRequest request = new StringRequest(Request.Method.POST, url,
                response -> {
                    try {
                        JSONObject json = new JSONObject(response);
                        if (json.optBoolean("status") || "true".equalsIgnoreCase(json.optString("status"))) {
                            com.profess0rpay.companion.sync.SyncState.verified(appContext, owner, false);
                            AccountInfo info = new AccountInfo();
                            info.setFullName(json.optString("fullname", "Profess0r Shop"));
                            info.setEmail(json.optString("email", "admin@domain.com"));
                            info.setBrandLogo(json.optString("brand_logo", ""));
                            info.setStoredCount(json.optInt("stored_count", 0));
                            info.setUsedCount(json.optInt("used_count", 0));
                            info.setErrorCount(json.optInt("error_count", 0));

                            // Parse Stored list
                            JSONArray storedArr = json.optJSONArray("stored");
                            if (storedArr != null) {
                                for (int i = 0; i < storedArr.length(); i++) {
                                    JSONObject itemObj = storedArr.getJSONObject(i);
                                    info.getStoredList().add(parseTransaction(itemObj, "stored"));
                                }
                            }

                            // Parse Used list
                            JSONArray usedArr = json.optJSONArray("used");
                            if (usedArr != null) {
                                for (int i = 0; i < usedArr.length(); i++) {
                                    JSONObject itemObj = usedArr.getJSONObject(i);
                                    info.getUsedList().add(parseTransaction(itemObj, "used"));
                                }
                            }

                            // Parse Error list
                            JSONArray errorArr = json.optJSONArray("error");
                            if (errorArr != null) {
                                for (int i = 0; i < errorArr.length(); i++) {
                                    JSONObject itemObj = errorArr.getJSONObject(i);
                                    info.getErrorList().add(parseTransaction(itemObj, "error"));
                                }
                            }

                            callback.onSuccess(info);
                        } else {
                            com.profess0rpay.companion.sync.SyncState.error(appContext, owner, json.optString("message", "Connection could not be verified"), com.profess0rpay.companion.sync.SyncWorker.rejected(json));
                            callback.onError(json.optString("message", "Failed to fetch dashboard data"));
                        }
                    } catch (Exception e) {
                        callback.onError("Parse error: " + e.getMessage());
                    }
                },
                error -> callback.onError("Network error: " + (error.getMessage() != null ? error.getMessage() : "Failed to load"))) {
            @Override
            protected Map<String, String> getParams() {
                Map<String, String> params = new HashMap<>();
                params.put("action-companion", "account-information");
                params.put("token", token);
                DeviceInfo.append(appContext, params);
                return params;
            }

            @Override
            public Map<String, String> getHeaders() {
                Map<String, String> headers = new HashMap<>();
                headers.put("User-Agent", "Profess0rPay-Companion/" + com.profess0rpay.companion.BuildConfig.VERSION_NAME);
                return headers;
            }
        };

        request.setRetryPolicy(new DefaultRetryPolicy(20000, 0, DefaultRetryPolicy.DEFAULT_BACKOFF_MULT));
        request.setShouldCache(false);
        requestQueue.add(request);
    }

    public void sendHeartbeat(String baseUrl, String adminPath, String token) {
        com.profess0rpay.companion.sync.SyncScheduler.kick(appContext, false);
    }

    public void fetchSenders(ApiCallback<java.util.List<String>> callback) {
        com.profess0rpay.companion.util.PrefManager prefs = new com.profess0rpay.companion.util.PrefManager(appContext);
        final String[] session = prefs.connectionSnapshot();
        StringRequest request = new StringRequest(Request.Method.POST, getEndpointUrl(session[0], session[1]), response -> {
            try {
                JSONObject json = new JSONObject(response);
                if (!json.optBoolean("status")) {
                    com.profess0rpay.companion.sync.SyncState.error(appContext, com.profess0rpay.companion.sync.SyncState.owner(session), json.optString("message", "Could not load senders"), com.profess0rpay.companion.sync.SyncWorker.rejected(json));
                    callback.onError(json.optString("message", "Could not load senders")); return;
                }
                JSONArray array = json.getJSONArray("senders"); java.util.List<String> senders = new java.util.ArrayList<>();
                for (int i = 0; i < array.length(); i++) {
                    String sender = array.getString(i).trim();
                    if (!sender.isEmpty()) senders.add(sender);
                }
                if (!com.profess0rpay.companion.sync.SyncState.owner(session).equals(com.profess0rpay.companion.sync.SyncState.owner(prefs))) return;
                callback.onSuccess(senders);
            } catch (Exception error) { callback.onError("Website returned an invalid sender list."); }
        }, error -> callback.onError("Could not refresh senders. Saved senders are still available.")) {
            @Override protected Map<String, String> getParams() {
                Map<String, String> params = new HashMap<>(); params.put("action-companion", "sms-transmit-sender"); params.put("token", session[2]); return params;
            }
            @Override public Map<String, String> getHeaders() {
                Map<String, String> h = new HashMap<>(); h.put("User-Agent", "Profess0rPay-Companion/" + com.profess0rpay.companion.BuildConfig.VERSION_NAME); return h;
            }
        };
        request.setShouldCache(false); request.setRetryPolicy(new DefaultRetryPolicy(20000, 0, 1)); requestQueue.add(request);
    }

    private TransactionItem parseTransaction(JSONObject obj, String defaultStatus) {
        TransactionItem item = new TransactionItem();
        item.setId(obj.optString("id"));
        item.setSender(obj.optString("sender"));
        item.setMessage(obj.optString("message"));
        item.setReason(obj.optString("reason", "--"));
        item.setSimSlot(obj.optString("simslot", "sim1"));
        item.setTimestamp(obj.optString("timestamp"));
        item.setStatus(obj.optString("status", defaultStatus));
        return item;
    }
}
