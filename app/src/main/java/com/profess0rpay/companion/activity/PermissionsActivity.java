package com.profess0rpay.companion.activity;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.widget.CheckBox;
import android.widget.ImageButton;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.profess0rpay.companion.R;

import java.util.ArrayList;
import java.util.List;

public class PermissionsActivity extends AppCompatActivity {

    private static final int PERMISSION_REQUEST_CODE = 2001;
    private CheckBox cbAgree;

    private final ActivityResultLauncher<Intent> batteryOptLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> proceedToLogin()
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_permissions);

        ImageButton btnBack = findViewById(R.id.btn_back);
        cbAgree = findViewById(R.id.cb_agree);
        MaterialButton btnGivePermissions = findViewById(R.id.btn_give_permissions);
        android.widget.TextView tvAgreePolicy = findViewById(R.id.tv_agree_policy);

        if (tvAgreePolicy != null) {
            String full = "I understand and agree to the Privacy Policy";
            android.text.SpannableString span = new android.text.SpannableString(full);
            int start = full.indexOf("Privacy Policy");
            if (start >= 0) {
                int end = start + "Privacy Policy".length();
                span.setSpan(new android.text.style.ClickableSpan() {
                    @Override
                    public void onClick(@NonNull android.view.View widget) {
                        com.profess0rpay.companion.util.PrivacyPolicyDialog.show(PermissionsActivity.this);
                    }
                    @Override
                    public void updateDrawState(@NonNull android.text.TextPaint ds) {
                        super.updateDrawState(ds);
                        ds.setColor(0xFF2563EB);
                        ds.setUnderlineText(true);
                    }
                }, start, end, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            tvAgreePolicy.setText(span);
            tvAgreePolicy.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
            tvAgreePolicy.setHighlightColor(android.graphics.Color.TRANSPARENT);
            tvAgreePolicy.setOnClickListener(v -> {
                if (tvAgreePolicy.getSelectionStart() == -1 && tvAgreePolicy.getSelectionEnd() == -1) {
                    cbAgree.toggle();
                }
            });
        }

        btnBack.setOnClickListener(v -> finish());
        cbAgree.setOnCheckedChangeListener((button, checked) -> btnGivePermissions.setEnabled(checked));

        btnGivePermissions.setOnClickListener(v -> {
            if (!cbAgree.isChecked()) {
                com.profess0rpay.companion.util.UiFeedback.show(this, "Please agree to the Privacy Policy to continue");
                return;
            }
            requestAppPermissions();
        });
    }

    private void requestAppPermissions() {
        List<String> permissions = new ArrayList<>();

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECEIVE_SMS) != PackageManager.PERMISSION_GRANTED) {
            permissions.add(Manifest.permission.RECEIVE_SMS);
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_SMS) != PackageManager.PERMISSION_GRANTED) {
            permissions.add(Manifest.permission.READ_SMS);
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
            permissions.add(Manifest.permission.READ_PHONE_STATE);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                permissions.add(Manifest.permission.POST_NOTIFICATIONS);
            }
        }

        if (!permissions.isEmpty()) {
            ActivityCompat.requestPermissions(this, permissions.toArray(new String[0]), PERMISSION_REQUEST_CODE);
        } else {
            checkBatteryOptimizationAndProceed();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSION_REQUEST_CODE) {
            checkBatteryOptimizationAndProceed();
        }
    }

    private void checkBatteryOptimizationAndProceed() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            if (pm != null && !pm.isIgnoringBatteryOptimizations(getPackageName())) {
                try {
                    Intent intent = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
                    intent.setData(Uri.parse("package:" + getPackageName()));
                    batteryOptLauncher.launch(intent);
                    return;
                } catch (Exception ignored) { }
            }
        }
        proceedToLogin();
    }

    private void proceedToLogin() {
        if (isFinishing() || isDestroyed()) return;
        startActivity(new Intent(PermissionsActivity.this, LoginActivity.class));
        finish();
    }
}
