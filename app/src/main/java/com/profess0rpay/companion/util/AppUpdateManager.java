package com.profess0rpay.companion.util;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.core.content.FileProvider;

import com.profess0rpay.companion.BuildConfig;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public final class AppUpdateManager {

    private static final String REPO = "profess0r-null/profess0rpay-app";
    private static final String API_LATEST_URL = "https://api.github.com/repos/" + REPO + "/releases/latest";
    private static final String WEB_LATEST_URL = "https://github.com/" + REPO + "/releases/latest";
    private static final String PREFS = "profess0rpay_update_prefs";
    private static final String KEY_LAST_CHECK = "last_check_ts";
    private static final String KEY_CACHED_VERSION = "cached_version";
    private static final String KEY_CACHED_URL = "cached_url";
    private static final String KEY_CACHED_NOTES = "cached_notes";
    private static final String KEY_CACHED_SIZE = "cached_size";
    private static final String KEY_DISMISSED_VERSION = "dismissed_version";
    private static final String KEY_DISMISSED_TS = "dismissed_ts";
    private static final long CHECK_TTL_MS = 6L * 60L * 60L * 1000L; // 6 hours
    private static final long DISMISS_COOLDOWN_MS = 24L * 60L * 60L * 1000L; // 24 hours

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private AppUpdateManager() {}

    public static final class UpdateInfo {
        public final String version;
        public final String apkUrl;
        public final String notes;
        public final long sizeBytes;

        public UpdateInfo(String version, String apkUrl, String notes, long sizeBytes) {
            this.version = version;
            this.apkUrl = apkUrl;
            this.notes = notes;
            this.sizeBytes = sizeBytes;
        }
    }

    public interface CheckCallback {
        void onResult(UpdateInfo availableUpdate, String errorMessage);
    }

    public static void dismissVersion(Context context, String version) {
        if (context == null || version == null) return;
        context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_DISMISSED_VERSION, normalizeVersion(version))
                .putLong(KEY_DISMISSED_TS, System.currentTimeMillis())
                .apply();
    }

    public static boolean isDismissed(Context context, String version) {
        if (context == null || version == null) return false;
        SharedPreferences sp = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String dismissed = sp.getString(KEY_DISMISSED_VERSION, "");
        if (!normalizeVersion(version).equals(dismissed)) return false;
        long dismissedTs = sp.getLong(KEY_DISMISSED_TS, 0L);
        return (System.currentTimeMillis() - dismissedTs) < DISMISS_COOLDOWN_MS;
    }

    public static void checkForUpdate(Context context, boolean force, CheckCallback callback) {
        if (context == null || callback == null) return;
        final Context appCtx = context.getApplicationContext();
        final SharedPreferences sp = appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);

        if (!force) {
            long lastTs = sp.getLong(KEY_LAST_CHECK, 0L);
            if (System.currentTimeMillis() - lastTs < CHECK_TTL_MS) {
                String cachedVer = sp.getString(KEY_CACHED_VERSION, "");
                String cachedUrl = sp.getString(KEY_CACHED_URL, "");
                String cachedNotes = sp.getString(KEY_CACHED_NOTES, "");
                long cachedSize = sp.getLong(KEY_CACHED_SIZE, 0L);
                if (!cachedVer.isEmpty() && !cachedUrl.isEmpty() && isNewerVersion(cachedVer, BuildConfig.VERSION_NAME)) {
                    MAIN.post(() -> callback.onResult(new UpdateInfo(cachedVer, cachedUrl, cachedNotes, cachedSize), null));
                } else {
                    MAIN.post(() -> callback.onResult(null, null));
                }
                return;
            }
        }

        EXECUTOR.execute(() -> {
            try {
                UpdateInfo info = fetchFromGitHubApi();
                if (info == null) {
                    info = fetchFromGitHubRedirect();
                }

                SharedPreferences.Editor ed = sp.edit().putLong(KEY_LAST_CHECK, System.currentTimeMillis());
                if (info != null) {
                    ed.putString(KEY_CACHED_VERSION, info.version)
                            .putString(KEY_CACHED_URL, info.apkUrl)
                            .putString(KEY_CACHED_NOTES, info.notes)
                            .putLong(KEY_CACHED_SIZE, info.sizeBytes);
                }
                ed.apply();

                final UpdateInfo result = (info != null && isNewerVersion(info.version, BuildConfig.VERSION_NAME))
                        ? info
                        : null;
                MAIN.post(() -> callback.onResult(result, null));
            } catch (Exception e) {
                MAIN.post(() -> callback.onResult(null, e.getMessage() != null ? e.getMessage() : "Unable to check updates"));
            }
        });
    }

    private static UpdateInfo fetchFromGitHubApi() {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(API_LATEST_URL).openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(12000);
            conn.setRequestProperty("Accept", "application/vnd.github+json");
            conn.setRequestProperty("User-Agent", "Profess0rPay-Companion/" + BuildConfig.VERSION_NAME);

            if (conn.getResponseCode() != 200) {
                return null;
            }
            StringBuilder sb = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line);
                }
            }

            JSONObject json = new JSONObject(sb.toString());
            String tag = json.optString("tag_name", "").trim();
            if (tag.isEmpty()) return null;

            String version = normalizeVersion(tag);
            String notes = cleanNotes(json.optString("body", ""));
            String apkUrl = "";
            long apkSize = 0L;

            JSONArray assets = json.optJSONArray("assets");
            if (assets != null) {
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject asset = assets.optJSONObject(i);
                    if (asset == null) continue;
                    String name = asset.optString("name", "");
                    String dlUrl = asset.optString("browser_download_url", "");
                    if (name.toLowerCase(Locale.US).endsWith(".apk") && isAllowedHost(dlUrl)) {
                        apkUrl = dlUrl;
                        apkSize = asset.optLong("size", 0L);
                        break;
                    }
                }
            }
            if (apkUrl.isEmpty()) {
                apkUrl = "https://github.com/" + REPO + "/releases/download/" + tag + "/Profess0rPay-" + tag + ".apk";
            }
            return new UpdateInfo(version, apkUrl, notes, apkSize);
        } catch (Exception ignored) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static UpdateInfo fetchFromGitHubRedirect() {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(WEB_LATEST_URL).openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setRequestMethod("HEAD");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(10000);
            conn.setRequestProperty("User-Agent", "Profess0rPay-Companion/" + BuildConfig.VERSION_NAME);

            int code = conn.getResponseCode();
            if (code >= 300 && code < 400) {
                String loc = conn.getHeaderField("Location");
                if (loc != null && loc.contains("/releases/tag/")) {
                    String tag = loc.substring(loc.lastIndexOf("/releases/tag/") + "/releases/tag/".length()).trim();
                    int q = tag.indexOf('?');
                    if (q > 0) tag = tag.substring(0, q);
                    if (!tag.isEmpty()) {
                        String version = normalizeVersion(tag);
                        String apkUrl = "https://github.com/" + REPO + "/releases/download/" + tag + "/Profess0rPay-" + tag + ".apk";
                        return new UpdateInfo(version, apkUrl, "New improvements and bug fixes are ready to install.", 0L);
                    }
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (conn != null) conn.disconnect();
        }
        return null;
    }

    public static void showUpdateDialog(Activity activity, UpdateInfo info) {
        if (activity == null || activity.isFinishing() || info == null) return;

        View view = android.view.LayoutInflater.from(activity).inflate(com.profess0rpay.companion.R.layout.dialog_app_update, null);
        TextView tvVersion = view.findViewById(com.profess0rpay.companion.R.id.tv_dialog_version);
        TextView tvNotes = view.findViewById(com.profess0rpay.companion.R.id.tv_dialog_notes);
        View boxProgress = view.findViewById(com.profess0rpay.companion.R.id.box_progress);
        TextView tvProgressLabel = view.findViewById(com.profess0rpay.companion.R.id.tv_progress_label);
        TextView tvProgressPct = view.findViewById(com.profess0rpay.companion.R.id.tv_progress_pct);
        com.google.android.material.progressindicator.LinearProgressIndicator pb = view.findViewById(com.profess0rpay.companion.R.id.pb_download);
        com.google.android.material.button.MaterialButton btnCancel = view.findViewById(com.profess0rpay.companion.R.id.btn_dialog_cancel);
        com.google.android.material.button.MaterialButton btnUpdate = view.findViewById(com.profess0rpay.companion.R.id.btn_dialog_update);

        String sizeStr = info.sizeBytes > 0
                ? String.format(Locale.US, " • %.1f MB", info.sizeBytes / (1024.0 * 1024.0))
                : "";
        tvVersion.setText("v" + BuildConfig.VERSION_NAME + " → v" + info.version + sizeStr);
        tvNotes.setText(info.notes != null && !info.notes.isEmpty()
                ? info.notes
                : "New improvements and bug fixes are ready to install.");

        AtomicBoolean cancelled = new AtomicBoolean(false);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setView(view)
                .create();

        dialog.setCancelable(false);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        btnCancel.setOnClickListener(v -> {
            cancelled.set(true);
            dialog.dismiss();
        });

        btnUpdate.setOnClickListener(v -> {
            btnUpdate.setEnabled(false);
            btnUpdate.setText("Downloading...");
            btnCancel.setText("Cancel");
            boxProgress.setVisibility(View.VISIBLE);
            pb.setIndeterminate(true);
            tvProgressLabel.setTextColor(0xFF475569);
            tvProgressLabel.setText("Connecting to GitHub...");
            tvProgressPct.setText("");

            EXECUTOR.execute(() -> {
                try {
                    File apkFile = downloadApk(activity, info.apkUrl, cancelled, (percent, downloaded, total) ->
                            MAIN.post(() -> {
                                if (!dialog.isShowing()) return;
                                if (total > 0) {
                                    pb.setIndeterminate(false);
                                    pb.setProgress(percent);
                                    tvProgressPct.setText(percent + "%");
                                    tvProgressLabel.setText(String.format(Locale.US,
                                            "Downloading (%.2f / %.2f MB)",
                                            downloaded / (1024.0 * 1024.0),
                                            total / (1024.0 * 1024.0)));
                                } else {
                                    pb.setIndeterminate(true);
                                    tvProgressPct.setText("");
                                    tvProgressLabel.setText(String.format(Locale.US,
                                            "Downloading %.2f MB...",
                                            downloaded / (1024.0 * 1024.0)));
                                }
                            }));

                    if (cancelled.get()) return;

                    MAIN.post(() -> {
                        if (dialog.isShowing()) dialog.dismiss();
                        installApk(activity, apkFile);
                    });
                } catch (Exception e) {
                    if (cancelled.get()) return;
                    MAIN.post(() -> {
                        if (!dialog.isShowing()) return;
                        pb.setIndeterminate(false);
                        pb.setProgress(0);
                        tvProgressPct.setText("");
                        tvProgressLabel.setTextColor(0xFFDC2626);
                        tvProgressLabel.setText("Failed: " + (e.getMessage() != null ? e.getMessage() : "Network error"));
                        btnUpdate.setEnabled(true);
                        btnUpdate.setText("Retry");
                    });
                }
            });
        });

        dialog.show();
    }

    private interface DownloadProgressListener {
        void onProgress(int percent, long downloadedBytes, long totalBytes);
    }

    private static File downloadApk(Context context, String startUrl, AtomicBoolean cancelled, DownloadProgressListener listener) throws Exception {
        String currentUrl = startUrl;
        HttpURLConnection conn = null;
        int redirects = 0;

        while (redirects < 6) {
            if (!isAllowedHost(currentUrl)) {
                throw new SecurityException("Blocked untrusted download host");
            }
            conn = (HttpURLConnection) new URL(currentUrl).openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(25000);
            conn.setRequestProperty("User-Agent", "Profess0rPay-Companion/" + BuildConfig.VERSION_NAME);

            int code = conn.getResponseCode();
            if (code == HttpURLConnection.HTTP_MOVED_TEMP
                    || code == HttpURLConnection.HTTP_MOVED_PERM
                    || code == HttpURLConnection.HTTP_SEE_OTHER
                    || code == 307 || code == 308) {
                String next = conn.getHeaderField("Location");
                conn.disconnect();
                if (next == null || next.isEmpty()) {
                    throw new IllegalStateException("Empty redirect location");
                }
                currentUrl = next;
                redirects++;
                continue;
            }
            if (code != HttpURLConnection.HTTP_OK) {
                conn.disconnect();
                throw new IllegalStateException("HTTP " + code);
            }
            break;
        }

        if (conn == null) {
            throw new IllegalStateException("Could not open download connection");
        }

        File dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
        if (dir == null) {
            dir = new File(context.getCacheDir(), "updates");
        }
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }

        File partFile = new File(dir, "Profess0rPay-update.apk.part");
        File finalFile = new File(dir, "Profess0rPay-update.apk");
        if (partFile.exists()) {
            //noinspection ResultOfMethodCallIgnored
            partFile.delete();
        }

        long totalBytes = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N
                ? conn.getContentLengthLong()
                : conn.getContentLength();

        try (InputStream in = new BufferedInputStream(conn.getInputStream());
             FileOutputStream out = new FileOutputStream(partFile)) {
            byte[] buf = new byte[16384];
            long downloaded = 0L;
            long lastNotify = 0L;
            int read;
            while ((read = in.read(buf)) != -1) {
                if (cancelled.get()) {
                    //noinspection ResultOfMethodCallIgnored
                    partFile.delete();
                    return null;
                }
                out.write(buf, 0, read);
                downloaded += read;
                long now = System.currentTimeMillis();
                if (now - lastNotify > 120 || (totalBytes > 0 && downloaded >= totalBytes)) {
                    lastNotify = now;
                    int pct = totalBytes > 0 ? (int) Math.min(100, (downloaded * 100L) / totalBytes) : 0;
                    listener.onProgress(pct, downloaded, totalBytes);
                }
            }
            out.flush();
        } finally {
            conn.disconnect();
        }

        if (!isValidApkFile(partFile)) {
            //noinspection ResultOfMethodCallIgnored
            partFile.delete();
            throw new IllegalStateException("Downloaded file is not a valid APK");
        }

        if (finalFile.exists()) {
            //noinspection ResultOfMethodCallIgnored
            finalFile.delete();
        }
        if (!partFile.renameTo(finalFile)) {
            throw new IllegalStateException("Failed to prepare update APK");
        }
        return finalFile;
    }

    public static void installApk(Activity activity, File apkFile) {
        if (activity == null || apkFile == null || !apkFile.exists()) return;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (!activity.getPackageManager().canRequestPackageInstalls()) {
                UiFeedback.show(activity, "Allow 'Install unknown apps' for Profess0rPay, then tap Update again.");
                Intent permIntent = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + activity.getPackageName()));
                permIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try {
                    activity.startActivity(permIntent);
                } catch (Exception ignored) {}
                return;
            }
        }

        Uri apkUri = FileProvider.getUriForFile(
                activity,
                activity.getPackageName() + ".fileprovider",
                apkFile
        );

        Intent installIntent = new Intent(Intent.ACTION_VIEW);
        installIntent.setDataAndType(apkUri, "application/vnd.android.package-archive");
        installIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            activity.startActivity(installIntent);
        } catch (Exception e) {
            UiFeedback.show(activity, "Could not launch installer: " + e.getMessage());
        }
    }

    private static boolean isValidApkFile(File file) {
        if (file == null || !file.exists() || file.length() < 10240) return false;
        try (FileInputStream fis = new FileInputStream(file)) {
            byte[] magic = new byte[4];
            if (fis.read(magic) != 4) return false;
            return magic[0] == 0x50 && magic[1] == 0x4B && magic[2] == 0x03 && magic[3] == 0x04;
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean isAllowedHost(String urlStr) {
        if (urlStr == null || !urlStr.startsWith("https://")) return false;
        try {
            String host = new URL(urlStr).getHost().toLowerCase(Locale.US);
            return host.equals("github.com")
                    || host.equals("objects.githubusercontent.com")
                    || host.equals("release-assets.githubusercontent.com")
                    || host.endsWith(".githubusercontent.com");
        } catch (Exception e) {
            return false;
        }
    }

    public static String normalizeVersion(String raw) {
        if (raw == null) return "0.0.0";
        String s = raw.trim();
        if (s.startsWith("v") || s.startsWith("V")) {
            s = s.substring(1);
        }
        int dash = s.indexOf('-');
        if (dash > 0) s = s.substring(0, dash);
        return s.trim();
    }

    public static boolean isNewerVersion(String candidate, String current) {
        int[] a = parseSemver(normalizeVersion(candidate));
        int[] b = parseSemver(normalizeVersion(current));
        for (int i = 0; i < 3; i++) {
            if (a[i] != b[i]) return a[i] > b[i];
        }
        return false;
    }

    private static int[] parseSemver(String v) {
        int[] parts = new int[]{0, 0, 0};
        if (v == null || v.isEmpty()) return parts;
        String[] tokens = v.split("\\.");
        for (int i = 0; i < Math.min(3, tokens.length); i++) {
            try {
                parts[i] = Integer.parseInt(tokens[i].replaceAll("[^0-9]", ""));
            } catch (NumberFormatException ignored) {}
        }
        return parts;
    }

    private static String cleanNotes(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return "New improvements and bug fixes are ready to install.";
        }
        String cleaned = raw.replaceAll("[#*`>]", "").replaceAll("\\r?\\n+", "\n").trim();
        if (cleaned.length() > 220) {
            cleaned = cleaned.substring(0, 217).trim() + "...";
        }
        return cleaned;
    }

    private static int dp(Context ctx, int value) {
        return Math.round(value * ctx.getResources().getDisplayMetrics().density);
    }
}
