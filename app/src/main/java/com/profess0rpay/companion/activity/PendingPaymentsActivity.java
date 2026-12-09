package com.profess0rpay.companion.activity;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.profess0rpay.companion.R;
import com.profess0rpay.companion.network.PendingPaymentsClient;
import com.profess0rpay.companion.util.PrefManager;

import org.json.JSONObject;

public final class PendingPaymentsActivity extends AppCompatActivity {
    public static final String EXTRA_ALERT_EVENT = "payment_alert_event";
    public static final String EXTRA_PAYMENT_REF = "payment_ref";
    private PendingPaymentsClient client;
    private String alert, reference;
    private View content, progress, actions;
    private TextView feedback;
    private MaterialButton retry, approve, reject, pair;
    private JSONObject payment;
    private boolean busy;
    private boolean canApprove, canReject;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        alert = getIntent().getStringExtra(EXTRA_ALERT_EVENT);
        reference = getIntent().getStringExtra(EXTRA_PAYMENT_REF);
        if (alert == null && reference == null) {
            startActivity(new Intent(this, MainActivity.class).putExtra(MainActivity.EXTRA_OPEN_PAYMENTS, true)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
            finish();
            return;
        }
        setContentView(R.layout.activity_payment_details);
        MaterialToolbar toolbar = findViewById(R.id.payment_detail_toolbar);
        toolbar.setTitle(R.string.payment_alert_details);
        toolbar.setNavigationIcon(androidx.appcompat.R.drawable.abc_ic_ab_back_material);
        toolbar.setNavigationContentDescription(R.string.payment_detail_back);
        toolbar.setNavigationOnClickListener(v -> finish());
        content = findViewById(R.id.payment_detail_content);
        progress = findViewById(R.id.payment_detail_progress);
        actions = findViewById(R.id.payment_detail_actions);
        feedback = findViewById(R.id.payment_detail_feedback);
        retry = findViewById(R.id.payment_detail_retry);
        approve = findViewById(R.id.payment_detail_approve);
        reject = findViewById(R.id.payment_detail_reject);
        pair = findViewById(R.id.payment_detail_pair);
        retry.setOnClickListener(v -> load());
        pair.setOnClickListener(v -> startActivity(new Intent(this, LoginActivity.class)
                .putExtra("reconnect", true).putExtra(LoginActivity.EXTRA_START_WITH_QR, true)));
        approve.setOnClickListener(v -> confirm(true));
        reject.setOnClickListener(v -> confirm(false));
        try {
            client = new PendingPaymentsClient(new PrefManager(this));
            load();
        } catch (IllegalArgumentException error) {
            showFailure(error.getMessage(), true);
        }
    }

    private void load() {
        if (busy || client == null) return;
        setBusy(true);
        retry.setVisibility(View.GONE);
        pair.setVisibility(View.GONE);
        PendingPaymentsClient.Callback loaded = result -> {
            if (isFinishing() || isDestroyed()) return;
            JSONObject updated = result.optJSONObject("payment");
            boolean ok = result.optBoolean("status") && updated != null;
            if (ok) {
                payment = updated;
                reference = payment.optString("ref");
                canApprove = result.optBoolean("can_approve");
                canReject = result.optBoolean("can_reject");
                render();
                setBusy(false);
                return;
            }
            String code = result.optString("code");
            if ("PAIR_REQUIRED".equals(code) || "FORBIDDEN".equals(code)) {
                payment = null;
                content.setVisibility(View.GONE);
            }
            setBusy(false);
            showFailure(result.optString("message", getString(R.string.pending_payments_load_failed)),
                    "PAIR_REQUIRED".equals(code));
        };
        if (reference != null) client.detail(reference, loaded);
        else client.loadAlert(alert, loaded);
    }

    private void render() {
        setText(R.id.payment_detail_amount, payment.optString("amount"));
        applyStatus(findViewById(R.id.payment_detail_status), payment.optString("payment_status"));
        setText(R.id.payment_detail_gateway, payment.optString("gateway"));
        setText(R.id.payment_detail_ref, payment.optString("ref"));
        setText(R.id.payment_detail_sender, payment.optString("sender"));
        setText(R.id.payment_detail_trx, payment.optString("trx_id"));
        setText(R.id.payment_detail_time, payment.optString("date"));
        renderCustomerSection();
        String sms = payment.optString("sms");
        findViewById(R.id.payment_detail_sms_card).setVisibility(sms.isEmpty() ? View.GONE : View.VISIBLE);
        setText(R.id.payment_detail_sms, sms);
        feedback.setVisibility(View.GONE);
        content.setVisibility(View.VISIBLE);
    }

    private void renderCustomerSection() {
        String name = cleanField(payment.optString("customer_name", ""));
        String email = cleanField(payment.optString("customer_email", ""));
        String phone = cleanField(payment.optString("customer_phone", ""));
        String source = cleanField(payment.optString("source", ""));

        boolean hasName = !name.isEmpty();
        boolean hasEmail = !email.isEmpty();
        boolean hasPhone = !phone.isEmpty();
        boolean hasSource = !source.isEmpty();
        boolean hasAny = hasName || hasEmail || hasPhone || hasSource;

        View card = findViewById(R.id.payment_detail_customer_card);
        if (card == null) return;
        card.setVisibility(hasAny ? View.VISIBLE : View.GONE);
        if (!hasAny) return;

        findViewById(R.id.row_customer_name).setVisibility(hasName ? View.VISIBLE : View.GONE);
        if (hasName) setText(R.id.payment_detail_customer_name, name);

        findViewById(R.id.div_customer_email).setVisibility(hasName && hasEmail ? View.VISIBLE : View.GONE);
        findViewById(R.id.row_customer_email).setVisibility(hasEmail ? View.VISIBLE : View.GONE);
        if (hasEmail) {
            setText(R.id.payment_detail_customer_email, email);
            View btnCopyEmail = findViewById(R.id.btn_copy_customer_email);
            if (btnCopyEmail != null) {
                btnCopyEmail.setOnClickListener(v -> copyToClipboard("Customer Email", email, "Email copied"));
            }
        }

        boolean prevBeforePhone = hasName || hasEmail;
        findViewById(R.id.div_customer_phone).setVisibility(prevBeforePhone && hasPhone ? View.VISIBLE : View.GONE);
        findViewById(R.id.row_customer_phone).setVisibility(hasPhone ? View.VISIBLE : View.GONE);
        if (hasPhone) {
            setText(R.id.payment_detail_customer_phone, phone);
            View btnCopyPhone = findViewById(R.id.btn_copy_customer_phone);
            if (btnCopyPhone != null) {
                btnCopyPhone.setOnClickListener(v -> copyToClipboard("Customer Phone", phone, "Phone copied"));
            }
            View btnCallPhone = findViewById(R.id.btn_call_customer_phone);
            if (btnCallPhone != null) {
                btnCallPhone.setOnClickListener(v -> {
                    try {
                        startActivity(new Intent(Intent.ACTION_DIAL, android.net.Uri.parse("tel:" + android.net.Uri.encode(phone))));
                    } catch (RuntimeException ignored) { }
                });
            }
        }

        boolean prevBeforeSource = prevBeforePhone || hasPhone;
        findViewById(R.id.div_customer_source).setVisibility(prevBeforeSource && hasSource ? View.VISIBLE : View.GONE);
        findViewById(R.id.row_customer_source).setVisibility(hasSource ? View.VISIBLE : View.GONE);
        if (hasSource) setText(R.id.payment_detail_source, source);
    }

    private void copyToClipboard(String label, String text, String feedbackMsg) {
        android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(android.content.ClipData.newPlainText(label, text));
            Snackbar.make(findViewById(R.id.payment_detail_root), feedbackMsg, Snackbar.LENGTH_SHORT).show();
        }
    }

    private static String cleanField(String v) {
        if (v == null) return "";
        String t = v.trim();
        return ("—".equals(t) || "--".equals(t) || "null".equalsIgnoreCase(t)) ? "" : t;
    }

    private void setText(int id, String value) {
        ((TextView) findViewById(id)).setText(value);
    }

    private void setBusy(boolean value) {
        busy = value;
        progress.setVisibility(value ? View.VISIBLE : View.GONE);
        actions.setVisibility(payment != null && (canApprove || canReject) ? View.VISIBLE : View.GONE);
        approve.setVisibility(canApprove ? View.VISIBLE : View.GONE);
        reject.setVisibility(canReject ? View.VISIBLE : View.GONE);
        approve.setEnabled(!value);
        reject.setEnabled(!value);
    }

    private void showFailure(String message, boolean needsPair) {
        feedback.setText(message);
        feedback.setVisibility(View.VISIBLE);
        retry.setVisibility(needsPair ? View.GONE : View.VISIBLE);
        pair.setVisibility(needsPair ? View.VISIBLE : View.GONE);
        actions.setVisibility(View.GONE);
    }

    private void confirm(boolean approved) {
        if (busy || payment == null) return;
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_payment_confirm, null);
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setView(dialogView)
                .create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
        }

        TextView title = dialogView.findViewById(R.id.confirm_title);
        TextView subtitle = dialogView.findViewById(R.id.confirm_subtitle);
        TextView amountGateway = dialogView.findViewById(R.id.confirm_amount_gateway);
        TextView trxRef = dialogView.findViewById(R.id.confirm_trx_ref);
        MaterialButton cancelBtn = dialogView.findViewById(R.id.confirm_cancel_btn);
        MaterialButton actionBtn = dialogView.findViewById(R.id.confirm_action_btn);

        if (approved) {
            title.setText("Approve payment?");
            subtitle.setText("This marks the payment as completed and notifies the merchant.");
            actionBtn.setText("Approve");
            actionBtn.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF059669));
        } else {
            title.setText("Reject payment?");
            subtitle.setText("This cancels the payment and cannot be undone.");
            actionBtn.setText("Reject");
            actionBtn.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFDC2626));
        }

        String amt = payment.optString("amount", "").trim();
        String gw = payment.optString("gateway", "").trim();
        amountGateway.setText((!gw.isEmpty() && !"—".equals(gw) && !"--".equals(gw)) ? (amt + " • " + gw) : amt);

        String trx = payment.optString("trx_id", "").trim();
        String cName = cleanField(payment.optString("customer_name", ""));
        String line2;
        if (!trx.isEmpty() && !"—".equals(trx) && !"--".equals(trx)) {
            line2 = "TrxID: " + trx;
        } else {
            line2 = "Ref: " + reference;
        }
        if (!cName.isEmpty()) {
            line2 = cName + " • " + line2;
        }
        trxRef.setText(line2);

        cancelBtn.setOnClickListener(v -> dialog.dismiss());
        actionBtn.setOnClickListener(v -> {
            dialog.dismiss();
            decide(approved);
        });
        dialog.show();
    }

    private void decide(boolean approved) {
        if (busy) return;
        setBusy(true);
        client.decide(reference, approved ? "approved" : "canceled", result -> {
            if (isFinishing() || isDestroyed()) return;
            setBusy(false);
            String message = result.optBoolean("status")
                    ? getString(approved ? R.string.pending_payments_approved : R.string.pending_payments_rejected)
                    : result.optString("message", getString(R.string.pending_payments_decision_failed));
            Snackbar.make(findViewById(R.id.payment_detail_root), message, Snackbar.LENGTH_LONG).show();
            load();
        });
    }

    public static void applyStatus(TextView label, String status) {
        int text = R.string.payment_status_unknown;
        int foreground = R.color.text_secondary, background = R.color.background;
        switch (status) {
            case "pending":
                text = R.string.payment_filter_review;
                foreground = R.color.payment_review_ink; background = R.color.payment_review_bg;
                break;
            case "completed":
                text = R.string.payment_filter_completed;
                foreground = R.color.payment_completed_ink; background = R.color.payment_completed_bg;
                break;
            case "canceled":
                text = R.string.payment_filter_canceled;
                foreground = R.color.payment_canceled_ink; background = R.color.payment_canceled_bg;
                break;
            case "refunded": text = R.string.payment_status_refunded; break;
            case "initiated": text = R.string.payment_status_initiated; break;
        }
        label.setText(text);
        label.setTextColor(androidx.core.content.ContextCompat.getColor(label.getContext(), foreground));
        label.setBackgroundTintList(ColorStateList.valueOf(androidx.core.content.ContextCompat.getColor(label.getContext(), background)));
    }
}
