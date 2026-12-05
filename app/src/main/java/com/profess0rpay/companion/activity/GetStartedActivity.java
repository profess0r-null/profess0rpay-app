package com.profess0rpay.companion.activity;

import android.content.Intent;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.UnderlineSpan;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.profess0rpay.companion.R;
import com.profess0rpay.companion.util.PrivacyPolicyDialog;

public class GetStartedActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_get_started);

        MaterialButton btnContinue = findViewById(R.id.btn_continue);
        btnContinue.setOnClickListener(v ->
                startActivity(new Intent(GetStartedActivity.this, PermissionsActivity.class))
        );

        TextView tvPrivacy = findViewById(R.id.tv_privacy_policy);
        if (tvPrivacy != null) {
            String full = "By continuing, you agree to our Privacy Policy";
            SpannableString span = new SpannableString(full);
            int start = full.indexOf("Privacy Policy");
            if (start >= 0) {
                int end = start + "Privacy Policy".length();
                span.setSpan(new ForegroundColorSpan(0xFF2563EB), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                span.setSpan(new UnderlineSpan(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            tvPrivacy.setText(span);
            tvPrivacy.setOnClickListener(v -> PrivacyPolicyDialog.show(GetStartedActivity.this));
        }
    }
}
