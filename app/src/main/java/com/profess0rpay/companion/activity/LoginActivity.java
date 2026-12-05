package com.profess0rpay.companion.activity;

import android.app.ProgressDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.profess0rpay.companion.R;
import com.profess0rpay.companion.network.ApiClient;
import com.profess0rpay.companion.service.Profess0rPayService;
import com.profess0rpay.companion.util.PrefManager;

public class LoginActivity extends AppCompatActivity {
    public static final String EXTRA_START_WITH_QR = "start_with_qr";

    private EditText etUrl, etOtp;
    private PrefManager prefManager;
    private ProgressDialog progressDialog;
    private boolean connecting;

    private final ActivityResultLauncher<Intent> qrScanLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    String scannedContent = result.getData().getStringExtra("scanned_qr_content");
                    if (scannedContent == null) {
                        scannedContent = result.getData().getStringExtra("SCAN_RESULT");
                    }

                    if (scannedContent != null) {
                        // New format: baseUrl----adminPath----otp
                        // Old format: baseUrl----otp (backward compat, adminPath defaults to "admin")
                        String[] parts = scannedContent.split("----", -1);
                        String url = "", adminPath = "admin", otp = "";

                        if (parts.length == 3) {
                            url = parts[0].trim();
                            adminPath = parts[1].trim();
                            otp = parts[2].trim();
                        } else if (parts.length == 2) {
                            url = parts[0].trim();
                            otp = parts[1].trim();
                        }

                        if (!url.isEmpty() && !otp.isEmpty()) {
                            etUrl.setText(url);
                            etOtp.setText(otp);
                            performLogin(url, adminPath, otp);
                        } else {
                            showConnectionError("The QR was read, but it is not a valid device pairing QR. Generate a fresh QR in the website Devices section.");
                        }
                    } else {
                        showConnectionError("The scanner returned no QR content. Please scan the Devices QR again.");
                    }
                } else {
                    String scanError = result.getData() == null ? null : result.getData().getStringExtra("scan_error");
                    showConnectionError(scanError == null ? "Scanning ended without returning a QR code. Check camera permission and scan the Devices QR again." : scanError);
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        prefManager = new PrefManager(this);

        // Safe null checks for all views
        ImageButton btnBack = findViewById(R.id.btn_back);
        etUrl = findViewById(R.id.et_url);
        etOtp = findViewById(R.id.et_otp);
        if (!prefManager.getBaseUrl().isEmpty()) etUrl.setText(prefManager.getBaseUrl());
        Button btnLogin = findViewById(R.id.btn_login);
        ImageButton btnQrScan = findViewById(R.id.btn_qr_scan);

        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }

        if (btnLogin != null) {
            btnLogin.setOnClickListener(v -> {
                if (etUrl == null || etOtp == null) return;
                String url = etUrl.getText().toString().trim();
                String otp = etOtp.getText().toString().trim();
                if (url.isEmpty()) {
                    etUrl.setError("Please enter Payment Panel URL");
                    etUrl.requestFocus();
                    return;
                }
                if (otp.isEmpty()) {
                    etOtp.setError("Please enter Pairing Key");
                    etOtp.requestFocus();
                    return;
                }
                // Manual login: use saved adminPath only if same portal URL, otherwise default to "admin"
                String adminPath = url.equalsIgnoreCase(prefManager.getBaseUrl()) ? prefManager.getAdminPath() : "admin";
                performLogin(url, adminPath, otp);
            });
        }

        if (btnQrScan != null) {
            btnQrScan.setOnClickListener(v -> {
                Intent intent = new Intent(LoginActivity.this, QrScanActivity.class);
                qrScanLauncher.launch(intent);
            });
            if (savedInstanceState == null && getIntent().getBooleanExtra(EXTRA_START_WITH_QR, false)) {
                btnQrScan.post(btnQrScan::performClick);
            }
        }
    }

    private void performLogin(String input, String path, String otp) {
        if (connecting) return;
        try {
            com.profess0rpay.companion.network.PortalAddress address = com.profess0rpay.companion.network.PortalAddress.parse(input, path);
            performLoginNormalized(address.baseUrl, address.adminPath, otp.trim());
        } catch (IllegalArgumentException error) { showConnectionError(error.getMessage()); }
    }
    private void performLoginNormalized(String url, String adminPath, String otp) {
        connecting = true;
        runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) return;
            if (progressDialog == null) {
                progressDialog = new ProgressDialog(this);
                progressDialog.setCancelable(false);
            }
            progressDialog.setMessage("Connecting to " + url + "...");
            progressDialog.show();
        });

        ApiClient.getInstance(this).connectDevice(url, adminPath, otp, new ApiClient.ApiCallback<String>() {
            @Override
            public void onSuccess(String token) {
                runOnUiThread(() -> {
                    if (progressDialog != null && progressDialog.isShowing()) {
                        progressDialog.dismiss();
                    }
                    if (isFinishing() || isDestroyed()) return;
                    com.profess0rpay.companion.service.PaymentAlertSync.detach(LoginActivity.this, prefManager);
                    if (!prefManager.saveConnection(url, adminPath, token)) {
                        connecting = false;
                        showConnectionError("Could not save the connection. Generate a new key and retry."); return;
                    }
                    com.profess0rpay.companion.sync.SyncState.paired(LoginActivity.this);
                    com.profess0rpay.companion.service.PaymentAlertSync.enableDefault(LoginActivity.this);
                    finishPairing();
                });
            }

            @Override
            public void onError(String errorMessage) {
                connecting = false;
                runOnUiThread(() -> {
                    if (progressDialog != null && progressDialog.isShowing()) {
                        progressDialog.dismiss();
                    }
                    if (!isFinishing() && !isDestroyed()) showConnectionError("Login failed: " + errorMessage);
                });
            }
        });
    }

    private void finishPairing() {
        if (isFinishing() || isDestroyed()) return;
        com.profess0rpay.companion.sync.SyncScheduler.start(this);
        if (prefManager.isServiceEnabled()) {
            try { androidx.core.content.ContextCompat.startForegroundService(this, new Intent(this, Profess0rPayService.class)); }
            catch (RuntimeException ignored) { }
        }
        Intent home = new Intent(this, MainActivity.class);
        home.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(home); finish();
    }

    @Override
    protected void onDestroy() {
        if (progressDialog != null && progressDialog.isShowing()) {
            try { progressDialog.dismiss(); } catch (Exception ignored) { }
        }
        progressDialog = null;
        super.onDestroy();
    }

    private void showConnectionError(String message) {
        if (isFinishing() || isDestroyed()) return;
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Connection not completed")
                .setMessage(message)
                .setPositiveButton("OK", null)
                .show();
    }
}
