package com.profess0rpay.companion.fragment;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.switchmaterial.SwitchMaterial;
import com.profess0rpay.companion.R;
import com.profess0rpay.companion.activity.LoginActivity;
import com.profess0rpay.companion.service.Profess0rPayService;
import com.profess0rpay.companion.service.PaymentAlertService;
import com.profess0rpay.companion.service.PaymentAlertSync;
import com.profess0rpay.companion.util.PrefManager;

public class SettingFragment extends Fragment {

    private PrefManager prefManager;
    private TextView tvUserName, tvUserEmail;
    private SwitchMaterial switchService, switchSms, switchNotif, switchBattery;
    private boolean updatingSwitches;
    private SwitchMaterial switchSyncNotification;
    private SwitchMaterial switchPaymentAlerts, switchPaymentAmount;
    private boolean updatingPaymentAlerts;
    private final androidx.activity.result.ActivityResultLauncher<String> notificationPermission =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
                    granted -> {
                        if (getView() == null) return;
                        if (granted) PaymentAlertSync.set(requireContext(), true, false);
                        updatePaymentAlertSwitches();
                    });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_setting, container, false);

        prefManager = new PrefManager(requireContext());

        tvUserName = view.findViewById(R.id.tv_settings_user_name);
        tvUserEmail = view.findViewById(R.id.tv_settings_user_email);

        switchService = view.findViewById(R.id.switch_service);
        switchSms = view.findViewById(R.id.switch_sms);
        switchNotif = view.findViewById(R.id.switch_notification_listener);
        switchBattery = view.findViewById(R.id.switch_battery);
        switchSyncNotification = view.findViewById(R.id.switch_sync_notification);
        switchPaymentAlerts = view.findViewById(R.id.switch_payment_alerts);
        switchPaymentAmount = view.findViewById(R.id.switch_payment_alert_amount);
        view.findViewById(R.id.payment_alert_android_settings).setOnClickListener(v -> openPaymentAndroidSettings());
        PaymentAlertService.ensureChannel(requireContext());
        switchPaymentAlerts.setOnCheckedChangeListener((button, enabled) -> {
            if (updatingPaymentAlerts) return;
            if (enabled && !PaymentAlertService.canShow(requireContext())) {
                if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(requireContext(),
                        Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
                } else {
                    openPaymentAndroidSettings();
                }
            } else {
                PaymentAlertSync.set(requireContext(), enabled, PaymentAlertSync.showAmount(requireContext()));
            }
            updatePaymentAlertSwitches();
        });
        switchPaymentAmount.setOnCheckedChangeListener((button, show) -> {
            if (!updatingPaymentAlerts) {
                PaymentAlertSync.set(requireContext(), true, show);
                updatePaymentAlertSwitches();
            }
        });

        LinearLayout btnDeleteSms = view.findViewById(R.id.btn_delete_sms);
        LinearLayout btnLogout = view.findViewById(R.id.btn_logout);

        tvUserName.setText(prefManager.getUserName());
        tvUserEmail.setText(prefManager.getUserEmail());

        view.findViewById(R.id.btn_settings_history).setOnClickListener(v -> startActivity(new Intent(requireContext(), com.profess0rpay.companion.activity.SyncHistoryActivity.class)));
        view.findViewById(R.id.btn_settings_setup).setOnClickListener(v -> startActivity(new Intent(requireContext(), com.profess0rpay.companion.activity.SetupCheckActivity.class)));
        view.findViewById(R.id.btn_settings_reconnect).setOnClickListener(v -> startActivity(new Intent(requireContext(), LoginActivity.class).putExtra("reconnect", true)));
        TextView tvVersion = view.findViewById(R.id.tv_settings_version);
        if (tvVersion != null) {
            tvVersion.setText("Current: v" + com.profess0rpay.companion.BuildConfig.VERSION_NAME + " • Tap to check");
        }
        View btnUpdates = view.findViewById(R.id.btn_settings_updates);
        if (btnUpdates != null) {
            btnUpdates.setOnClickListener(v -> {
                if (tvVersion != null) tvVersion.setText("Checking GitHub Releases...");
                com.profess0rpay.companion.util.AppUpdateManager.checkForUpdate(requireContext(), true, (info, err) -> {
                    if (!isAdded() || getActivity() == null) return;
                    if (tvVersion != null) {
                        tvVersion.setText("Current: v" + com.profess0rpay.companion.BuildConfig.VERSION_NAME + " • Tap to check");
                    }
                    if (info != null) {
                        com.profess0rpay.companion.util.AppUpdateManager.showUpdateDialog(requireActivity(), info);
                    } else if (err != null && !err.isEmpty()) {
                        com.profess0rpay.companion.util.UiFeedback.show(requireContext(), "Update check failed: " + err);
                    } else {
                        com.profess0rpay.companion.util.UiFeedback.show(requireContext(), "You're on the latest version (v" + com.profess0rpay.companion.BuildConfig.VERSION_NAME + ")");
                    }
                });
            });
        }
        setupSwitches();
        switchSyncNotification.setOnCheckedChangeListener((button, checked) -> {
            if (updatingSwitches) return;
            // Android owns notification-channel visibility; never stop syncing to hide it.
            updatingSwitches = true;
            switchSyncNotification.setChecked(isSyncNotificationVisible());
            updatingSwitches = false;
            Intent intent;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (androidx.core.app.NotificationManagerCompat.from(requireContext()).areNotificationsEnabled()) {
                    intent = new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, requireContext().getPackageName())
                            .putExtra(Settings.EXTRA_CHANNEL_ID, com.profess0rpay.companion.Profess0rPayApp.CHANNEL_ID);
                } else {
                    intent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, requireContext().getPackageName());
                }
            } else {
                intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + requireContext().getPackageName()));
            }
            try { startActivity(intent); }
            catch (android.content.ActivityNotFoundException error) {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + requireContext().getPackageName())));
            }
        });

        btnDeleteSms.setOnClickListener(v -> showDeleteConfirmDialog());
        btnLogout.setOnClickListener(v -> showLogoutConfirmDialog());

        return view;
    }

    private void setupSwitches() {
        // Service Status
        switchService.setChecked(prefManager.isServiceEnabled());
        switchService.setOnCheckedChangeListener((btn, isChecked) -> {
            if (updatingSwitches) return;
            prefManager.setServiceEnabled(isChecked);
            if (isChecked) {
                com.profess0rpay.companion.sync.SyncScheduler.start(requireContext());
                try { ContextCompat.startForegroundService(requireContext(), new Intent(requireContext(), Profess0rPayService.class)); } catch (RuntimeException ignored) { }
            } else {
                requireContext().stopService(new Intent(requireContext(), Profess0rPayService.class));
                com.profess0rpay.companion.sync.SyncScheduler.stop(requireContext());
            }
        });

        // SMS Permission
        boolean hasSmsPerm = ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED;
        switchSms.setChecked(hasSmsPerm && prefManager.isSmsEnabled());
        switchSms.setOnCheckedChangeListener((btn, isChecked) -> {
            if (updatingSwitches) return;
            prefManager.setSmsEnabled(isChecked);
            if (isChecked && ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.RECEIVE_SMS) != PackageManager.PERMISSION_GRANTED) {
                Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                intent.setData(Uri.parse("package:" + requireContext().getPackageName()));
                startActivity(intent);
            }
        });

        // Notification Listener
        switchNotif.setChecked(isNotificationAccessGranted() && prefManager.isNotificationListenerEnabled());
        switchNotif.setOnCheckedChangeListener((btn, isChecked) -> {
            if (updatingSwitches) return;
            prefManager.setNotificationListenerEnabled(isChecked);
            if (isChecked && !isNotificationAccessGranted()) {
                try {
                    Intent intent = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS);
                    startActivity(intent);
                } catch (Exception ignored) { }
            }
        });

        // Battery Optimization
        boolean isIgnoringBattery = false;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PowerManager pm = (PowerManager) requireContext().getSystemService(Context.POWER_SERVICE);
            if (pm != null) {
                isIgnoringBattery = pm.isIgnoringBatteryOptimizations(requireContext().getPackageName());
            }
        }
        switchBattery.setChecked(isIgnoringBattery);
        switchBattery.setOnCheckedChangeListener((btn, isChecked) -> {
            if (updatingSwitches) return;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                try {
                    Intent intent = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
                    intent.setData(Uri.parse("package:" + requireContext().getPackageName()));
                    startActivity(intent);
                } catch (Exception ignored) {}
            }
        });
    }

    private boolean deletingSms;
    private void showDeleteConfirmDialog() {
        if (deletingSms) return;
        View pickerView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_delete_sms, null);
        androidx.appcompat.app.AlertDialog picker = new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                .setView(pickerView)
                .create();
        if (picker.getWindow() != null) {
            picker.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
        }

        android.widget.CheckBox cbPending = pickerView.findViewById(R.id.cb_del_pending);
        android.widget.CheckBox cbSynced = pickerView.findViewById(R.id.cb_del_synced);
        android.widget.CheckBox cbFailed = pickerView.findViewById(R.id.cb_del_failed);

        pickerView.findViewById(R.id.row_del_pending).setOnClickListener(v -> cbPending.toggle());
        pickerView.findViewById(R.id.row_del_synced).setOnClickListener(v -> cbSynced.toggle());
        pickerView.findViewById(R.id.row_del_failed).setOnClickListener(v -> cbFailed.toggle());

        pickerView.findViewById(R.id.btn_del_cancel).setOnClickListener(v -> picker.dismiss());
        pickerView.findViewById(R.id.btn_del_continue).setOnClickListener(v -> {
            boolean delPending = cbPending.isChecked();
            boolean delSynced = cbSynced.isChecked();
            boolean delFailed = cbFailed.isChecked();
            if (!delPending && !delSynced && !delFailed) {
                com.profess0rpay.companion.util.UiFeedback.show(requireContext(), "Choose at least one category.");
                return;
            }
            picker.dismiss();
            deleteLocalSms(delPending, delSynced, delFailed);
        });
        picker.show();
    }

    private void deleteLocalSms(boolean pending, boolean synced, boolean failed) {
        if (deletingSms) return;
        deletingSms = true;
        final Context app = requireContext().getApplicationContext();
        final String owner = com.profess0rpay.companion.sync.SyncState.owner(prefManager);
        com.profess0rpay.companion.sync.Outbox.IO.execute(() -> {
            String result;
            try (com.profess0rpay.companion.sync.Outbox db = new com.profess0rpay.companion.sync.Outbox(app)) {
                int removed = db.clearLocal(owner, pending, synced, failed);
                result = removed > 0 ? "Cleared " + removed + " local SMS record(s)." : "No matching local SMS records found.";
            } catch (RuntimeException error) {
                result = "Could not clear local SMS history.";
            }
            final String message = result;
            new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> finishSmsDeletion(message, true));
        });
    }
    private void finishSmsDeletion(String message,boolean refresh){
        deletingSms=false;if(!isAdded()||getView()==null)return;
        com.profess0rpay.companion.util.UiFeedback.show(requireContext(),message);
        if(refresh){androidx.fragment.app.Fragment home=getParentFragmentManager().findFragmentByTag("home");if(home instanceof HomeFragment&&home.isAdded()&&home.getView()!=null)((HomeFragment)home).refreshData();}
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        PaymentAlertSync.observe(requireContext(), getViewLifecycleOwner(), ignored -> updatePaymentAlertSwitches());
        updatePaymentAlertSwitches();
    }

    private void updatePaymentAlertSwitches() {
        View view = getView();
        if (view == null) return;
        Context context = requireContext();
        boolean enabled = PaymentAlertSync.enabled(context);
        boolean allowed = PaymentAlertService.canShow(context);
        updatingPaymentAlerts = true;
        switchPaymentAlerts.setChecked(enabled);
        switchPaymentAmount.setChecked(PaymentAlertSync.showAmount(context));
        view.findViewById(R.id.payment_alert_amount_row).setVisibility(enabled ? View.VISIBLE : View.GONE);
        view.findViewById(R.id.payment_alert_android_settings).setVisibility(allowed ? View.GONE : View.VISIBLE);
        updatingPaymentAlerts = false;
        int message = enabled ? R.string.payment_alerts_description : R.string.payment_alert_registration_off;
        if (!allowed) message = R.string.payment_alerts_blocked;
        else if (enabled) {
            switch (PaymentAlertSync.state(context)) {
                case "PAIR_REQUIRED": message = R.string.payment_alerts_pair; break;
                case "FORBIDDEN": message = R.string.payment_alerts_forbidden; break;
                case "retry": message = R.string.payment_alerts_retry; break;
                case "syncing": message = R.string.payment_alerts_syncing; break;
                case "on": message = R.string.payment_alert_registration_ready; break;
            }
        }
        ((TextView) view.findViewById(R.id.payment_alert_settings_hint)).setText(message);
    }

    private void openPaymentAndroidSettings() {
        Context context = requireContext();
        String packageName = context.getPackageName();
        Intent details = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + packageName));
        if (Build.VERSION.SDK_INT < 26) {
            startActivity(details);
            return;
        }
        boolean appEnabled = androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled();
        Intent settings = new Intent(appEnabled ? Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS
                : Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName);
        if (appEnabled) settings.putExtra(Settings.EXTRA_CHANNEL_ID, PaymentAlertService.CHANNEL);
        try { startActivity(settings); }
        catch (android.content.ActivityNotFoundException error) { startActivity(details); }
    }

    @Override public void onResume() {
        super.onResume();
        updatePaymentAlertSwitches();
        if (PaymentAlertSync.enabled(requireContext())) PaymentAlertSync.schedule(requireContext());
        if (switchService == null) return;
        updatingSwitches = true;
        switchService.setChecked(prefManager.isServiceEnabled());
        switchSms.setChecked(prefManager.isSmsEnabled() && ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED);
        if (switchNotif != null) {
            switchNotif.setChecked(isNotificationAccessGranted() && prefManager.isNotificationListenerEnabled());
        }
        PowerManager power = (PowerManager) requireContext().getSystemService(Context.POWER_SERVICE);
        switchBattery.setChecked(power != null && power.isIgnoringBatteryOptimizations(requireContext().getPackageName()));
        switchSyncNotification.setChecked(isSyncNotificationVisible());
        updatingSwitches = false;
    }

    private boolean isNotificationAccessGranted() {
        return androidx.core.app.NotificationManagerCompat.getEnabledListenerPackages(requireContext())
                .contains(requireContext().getPackageName());
    }

    private boolean isSyncNotificationVisible() {
        if (!androidx.core.app.NotificationManagerCompat.from(requireContext()).areNotificationsEnabled()) return false;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            android.app.NotificationManager manager = requireContext().getSystemService(android.app.NotificationManager.class);
            android.app.NotificationChannel channel = manager == null ? null : manager.getNotificationChannel(
                    com.profess0rpay.companion.Profess0rPayApp.CHANNEL_ID);
            return channel != null && channel.getImportance() != android.app.NotificationManager.IMPORTANCE_NONE;
        }
        return true;
    }

    private void showLogoutConfirmDialog() {
        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_payment_confirm, null);
        androidx.appcompat.app.AlertDialog dialog = new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                .setView(dialogView)
                .create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
        }

        TextView title = dialogView.findViewById(R.id.confirm_title);
        TextView subtitle = dialogView.findViewById(R.id.confirm_subtitle);
        View summaryBox = dialogView.findViewById(R.id.confirm_summary_box);
        com.google.android.material.button.MaterialButton cancelBtn = dialogView.findViewById(R.id.confirm_cancel_btn);
        com.google.android.material.button.MaterialButton actionBtn = dialogView.findViewById(R.id.confirm_action_btn);

        title.setText("Log out?");
        subtitle.setText("SMS syncing will stop on this device. You can reconnect anytime using a QR code.");
        if (summaryBox != null) summaryBox.setVisibility(View.GONE);
        actionBtn.setText("Log out");
        actionBtn.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFDC2626));

        cancelBtn.setOnClickListener(v -> dialog.dismiss());
        actionBtn.setOnClickListener(v -> {
            dialog.dismiss();
            requireContext().stopService(new Intent(requireContext(), Profess0rPayService.class));
            com.profess0rpay.companion.sync.SyncScheduler.stop(requireContext());
            PaymentAlertSync.detach(requireContext(), prefManager);
            prefManager.clear();

            Intent intent = new Intent(requireContext(), LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
        });
        dialog.show();
    }
}
