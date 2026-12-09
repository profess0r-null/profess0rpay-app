package com.profess0rpay.companion.activity;

import android.Manifest;
import android.app.ActivityManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.profess0rpay.companion.R;
import com.profess0rpay.companion.sync.SyncScheduler;
import com.profess0rpay.companion.sync.SyncState;
import com.profess0rpay.companion.util.PrefManager;
import com.profess0rpay.companion.view.FeatureUi;

public class SetupCheckActivity extends AppCompatActivity {

    private LinearLayout essentialList;
    private LinearLayout additionalList;
    private TextView statusIcon, statusTitle, statusNote, statusPill;
    private View statusIconBg, offlineBanner;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_setup_check);

        MaterialToolbar toolbar = findViewById(R.id.setup_toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        essentialList = findViewById(R.id.setup_essential_list);
        additionalList = findViewById(R.id.setup_additional_list);
        statusIcon = findViewById(R.id.setup_status_icon);
        statusIconBg = findViewById(R.id.setup_status_icon_bg);
        statusTitle = findViewById(R.id.setup_status_title);
        statusNote = findViewById(R.id.setup_status_note);
        statusPill = findViewById(R.id.setup_status_pill);
        offlineBanner = findViewById(R.id.setup_offline_banner);
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private boolean granted(String permission) {
        return ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED;
    }

    private void appSettings() {
        open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
    }

    private void open(Intent i) {
        try {
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            new AlertDialog.Builder(this)
                    .setMessage("This phone does not provide that settings screen. Open the app settings manually.")
                    .setPositiveButton("OK", null)
                    .show();
        }
    }

    private GradientDrawable pillBg(int color, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(FeatureUi.dp(this, radiusDp));
        return d;
    }

    private void addRow(LinearLayout parent, String title, String subtitle, String badgeText, int stateType, Runnable action) {
        // stateType: 0 = ready (emerald), 1 = action needed (blue/amber), 2 = neutral/optional (slate)
        if (parent.getChildCount() > 0) {
            View div = new View(this);
            div.setBackgroundColor(Color.parseColor("#F1F5F9"));
            parent.addView(div, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, FeatureUi.dp(this, 1)));
        }

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(FeatureUi.dp(this, 56));
        row.setPadding(0, FeatureUi.dp(this, 10), 0, FeatureUi.dp(this, 10));

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);

        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextSize(14f);
        tvTitle.setTextColor(Color.parseColor("#0F172A"));
        tvTitle.setTypeface(ResourcesCompat.getFont(this, R.font.poppins_medium));
        textCol.addView(tvTitle);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView tvSub = new TextView(this);
            tvSub.setText(subtitle);
            tvSub.setTextSize(11.5f);
            tvSub.setTextColor(Color.parseColor("#64748B"));
            tvSub.setTypeface(ResourcesCompat.getFont(this, R.font.poppins_regular));
            textCol.addView(tvSub);
        }

        LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        textLp.setMarginEnd(FeatureUi.dp(this, 10));
        row.addView(textCol, textLp);

        int bgCol = stateType == 0 ? Color.parseColor("#ECFDF5")
                : stateType == 1 ? Color.parseColor("#EFF6FF")
                : Color.parseColor("#F1F5F9");
        int fgCol = stateType == 0 ? Color.parseColor("#059669")
                : stateType == 1 ? Color.parseColor("#2563EB")
                : Color.parseColor("#64748B");

        TextView badge = new TextView(this);
        badge.setText(badgeText);
        badge.setTextSize(11.5f);
        badge.setTextColor(fgCol);
        badge.setTypeface(ResourcesCompat.getFont(this, R.font.poppins_semibold));
        badge.setBackground(pillBg(bgCol, 20));
        badge.setGravity(Gravity.CENTER);
        badge.setPadding(FeatureUi.dp(this, 11), FeatureUi.dp(this, 4), FeatureUi.dp(this, 11), FeatureUi.dp(this, 4));
        row.addView(badge);

        if (action != null) {
            ImageView chevron = new ImageView(this);
            chevron.setImageResource(R.drawable.ic_chevron_right);
            chevron.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams chLp = new LinearLayout.LayoutParams(FeatureUi.dp(this, 18), FeatureUi.dp(this, 18));
            chLp.setMarginStart(FeatureUi.dp(this, 6));
            row.addView(chevron, chLp);

            android.util.TypedValue outValue = new android.util.TypedValue();
            getTheme().resolveAttribute(android.R.attr.selectableItemBackground, outValue, true);
            row.setBackgroundResource(outValue.resourceId);
            row.setClickable(true);
            row.setFocusable(true);
            row.setOnClickListener(v -> action.run());
        }

        row.setContentDescription(title + ", " + badgeText);
        parent.addView(row);
    }

    private void render() {
        if (essentialList == null) return;
        essentialList.removeAllViews();
        additionalList.removeAllViews();

        PrefManager p = new PrefManager(this);
        boolean sms = granted(Manifest.permission.RECEIVE_SMS);
        PowerManager power = (PowerManager) getSystemService(POWER_SERVICE);
        boolean battery = power != null && power.isIgnoringBatteryOptimizations(getPackageName());
        ActivityManager manager = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
        boolean restricted = Build.VERSION.SDK_INT >= 28 && manager != null && manager.isBackgroundRestricted();
        boolean batteryReady = battery && !restricted;
        boolean serviceOn = p.isServiceEnabled();
        boolean reconnect = SyncState.reconnect(this);
        boolean online = isNetworkConnected(this);

        int readyCount = (sms ? 1 : 0) + (serviceOn ? 1 : 0) + (batteryReady ? 1 : 0) + (reconnect ? 0 : 1);
        int totalCount = reconnect ? 4 : 3;
        if (!reconnect) readyCount = (sms ? 1 : 0) + (serviceOn ? 1 : 0) + (batteryReady ? 1 : 0);

        boolean allReady = sms && serviceOn && !reconnect && batteryReady && online;

        String title = !sms ? "Allow SMS access"
                : !serviceOn ? "Sync is paused"
                : reconnect ? "Reconnect your website"
                : !batteryReady ? "Review background access"
                : !online ? "Waiting for internet"
                : "Your phone is ready";
        String note = !sms ? "Allow payment SMS to reach the app."
                : !serviceOn ? "Turn on sync to forward messages."
                : reconnect ? "Connect again to resume syncing."
                : !batteryReady ? "Disable battery restrictions for instant sync."
                : !online ? "Saved messages will sync when connected."
                : "All essential settings are enabled.";

        statusTitle.setText(title);
        statusNote.setText(note);
        statusIcon.setText(allReady ? "✓" : "!");
        statusIcon.setTextColor(Color.parseColor(allReady ? "#059669" : "#2563EB"));
        statusIconBg.setBackground(pillBg(Color.parseColor(allReady ? "#ECFDF5" : "#EFF6FF"), 22));

        statusPill.setText(readyCount + "/" + totalCount + (allReady ? " Ready" : ""));
        statusPill.setTextColor(Color.parseColor(allReady ? "#059669" : "#D97706"));
        statusPill.setBackground(pillBg(Color.parseColor(allReady ? "#ECFDF5" : "#FFFBEB"), 20));

        offlineBanner.setVisibility(online ? View.GONE : View.VISIBLE);

        addRow(essentialList,
                "SMS access",
                "Reads incoming wallet payment SMS",
                sms ? "Allowed" : "Allow",
                sms ? 0 : 1,
                sms ? null : () -> ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.RECEIVE_SMS}, 101));

        addRow(essentialList,
                "Payment sync",
                "Background service for real-time sync",
                serviceOn ? "On" : "Turn on",
                serviceOn ? 0 : 1,
                serviceOn ? null : () -> {
                    p.setServiceEnabled(true);
                    SyncScheduler.start(this);
                    render();
                });

        addRow(essentialList,
                "Battery & background",
                "Prevents Android from pausing sync",
                batteryReady ? "Ready" : "Review",
                batteryReady ? 0 : 1,
                batteryReady ? null : () -> {
                    if (restricted) appSettings();
                    else open(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
                });

        if (reconnect) {
            addRow(essentialList,
                    "Website connection",
                    "Re-pair device with your admin panel",
                    "Reconnect",
                    1,
                    () -> startActivity(new Intent(this, LoginActivity.class).putExtra("reconnect", true)));
        }

        boolean phone = granted(Manifest.permission.READ_PHONE_STATE);
        addRow(additionalList,
                "Automatic SIM detection",
                "Tags each SMS with SIM 1 or SIM 2",
                phone ? "Allowed" : "Optional",
                phone ? 0 : 2,
                phone ? null : () -> ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.READ_PHONE_STATE}, 102));

        boolean listener = NotificationManagerCompat.getEnabledListenerPackages(this).contains(getPackageName());
        addRow(additionalList,
                "Wallet app notifications",
                "Read bKash/Nagad/Rocket app alerts",
                listener ? "Allowed" : "Optional",
                listener ? 0 : 2,
                () -> open(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));

        addRow(additionalList,
                "App info & permissions",
                "Manage Android system permissions",
                "Open",
                2,
                this::appSettings);

        addRow(additionalList,
                "Internet connection",
                "Required for syncing with portal",
                online ? "Connected" : "Offline",
                online ? 0 : 1,
                () -> open(new Intent(Settings.ACTION_WIRELESS_SETTINGS)));
    }

    public static boolean isNetworkConnected(Context c) {
        ConnectivityManager m = (ConnectivityManager) c.getSystemService(CONNECTIVITY_SERVICE);
        if (m == null) return false;
        Network n = m.getActiveNetwork();
        NetworkCapabilities cap = n == null ? null : m.getNetworkCapabilities(n);
        return cap != null && (cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                || cap.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
                || cap.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
                || cap.hasTransport(NetworkCapabilities.TRANSPORT_VPN));
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        render();
        if (results.length > 0 && results[0] != PackageManager.PERMISSION_GRANTED) {
            new AlertDialog.Builder(this)
                    .setMessage("Permission was not granted. If Android no longer prompts, enable it in App settings.")
                    .setPositiveButton("App settings", (d, w) -> appSettings())
                    .setNegativeButton("Later", null)
                    .show();
        }
    }
}
