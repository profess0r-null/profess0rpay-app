package com.profess0rpay.companion.activity;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.ToneGenerator;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import com.journeyapps.barcodescanner.BarcodeCallback;
import com.journeyapps.barcodescanner.BarcodeResult;
import com.journeyapps.barcodescanner.CameraPreview;
import com.journeyapps.barcodescanner.DecoratedBarcodeView;
import com.profess0rpay.companion.R;

public class QrScanActivity extends AppCompatActivity {
    private DecoratedBarcodeView scanner;
    private boolean completed;
    private boolean torchOn;
    private final ActivityResultLauncher<String> cameraPermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    if (!completed && !isFinishing()) scanner.resume();
                } else {
                    fail("Camera permission is required to scan the pairing QR. Enable Camera permission in app settings and try again.");
                }
            });

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_qr_scan);
        scanner = findViewById(R.id.barcode_scanner);
        scanner.setStatusText("");
        findViewById(R.id.btn_close).setOnClickListener(v -> finish());
        android.view.View torch = findViewById(R.id.btn_torch);
        torch.setEnabled(getPackageManager().hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH));
        torch.setOnClickListener(v -> {
            try {
                torchOn = !torchOn;
                if (torchOn) scanner.setTorchOn(); else scanner.setTorchOff();
            } catch (RuntimeException ignored) {
                torchOn = !torchOn;
            }
        });
        scanner.getBarcodeView().addStateListener(new CameraPreview.StateListener() {
            @Override public void previewSized() { }
            @Override public void previewStarted() { }
            @Override public void previewStopped() { }
            @Override public void cameraClosed() { }
            @Override public void cameraError(Exception error) {
                fail("Could not open the camera. Close other camera apps, then scan again.");
            }
        });
        scanner.decodeSingle(new BarcodeCallback() {
            @Override public void barcodeResult(BarcodeResult result) {
                if (completed || result == null || result.getText() == null) return;
                completed = true;
                playScanSuccessFeedback();
                Intent data = new Intent();
                data.putExtra("scanned_qr_content", result.getText());
                data.putExtra("SCAN_RESULT", result.getText());
                setResult(RESULT_OK, data);
                scanner.pause();
                finish();
            }
        });
        if (state == null && !hasCameraPermission()) cameraPermission.launch(Manifest.permission.CAMERA);
    }

    private void playScanSuccessFeedback() {
        Context appCtx = getApplicationContext();
        try {
            AudioManager am = (AudioManager) appCtx.getSystemService(Context.AUDIO_SERVICE);
            boolean canPlaySound = (am == null || am.getRingerMode() != AudioManager.RINGER_MODE_SILENT);
            if (canPlaySound) {
                MediaPlayer mp = MediaPlayer.create(appCtx, R.raw.pos_success);
                if (mp != null) {
                    mp.setVolume(1.0f, 1.0f);
                    mp.setOnCompletionListener(MediaPlayer::release);
                    mp.setOnErrorListener((player, what, extra) -> {
                        player.release();
                        return true;
                    });
                    mp.start();
                } else {
                    playFallbackBeep();
                }
            }
        } catch (RuntimeException ignored) {
            playFallbackBeep();
        }
        try {
            Vibrator vibrator = null;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                VibratorManager vm = (VibratorManager) appCtx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
                if (vm != null) vibrator = vm.getDefaultVibrator();
            } else {
                vibrator = (Vibrator) appCtx.getSystemService(Context.VIBRATOR_SERVICE);
            }
            if (vibrator != null && vibrator.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(60, VibrationEffect.DEFAULT_AMPLITUDE));
                } else {
                    vibrator.vibrate(60);
                }
            }
        } catch (RuntimeException ignored) { }
    }

    private void playFallbackBeep() {
        try {
            ToneGenerator tg = new ToneGenerator(AudioManager.STREAM_MUSIC, 90);
            tg.startTone(ToneGenerator.TONE_PROP_BEEP, 150);
            new Handler(Looper.getMainLooper()).postDelayed(tg::release, 250);
        } catch (RuntimeException ignored) { }
    }

    private boolean hasCameraPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED;
    }
    private void fail(String message) {
        if (completed || isFinishing()) return;
        completed = true;
        setResult(RESULT_CANCELED, new Intent().putExtra("scan_error", message));
        finish();
    }
    @Override protected void onResume() {
        super.onResume();
        if (hasCameraPermission() && !completed) scanner.resume();
    }
    @Override protected void onPause() {
        scanner.pause();
        super.onPause();
    }
}
