package com.profess0rpay.companion.util;

import android.app.Activity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageButton;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.profess0rpay.companion.R;

public final class PrivacyPolicyDialog {

    private PrivacyPolicyDialog() {}

    public static void show(Activity activity) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        BottomSheetDialog dialog = new BottomSheetDialog(activity);
        View view = LayoutInflater.from(activity).inflate(R.layout.dialog_privacy_policy, null);
        dialog.setContentView(view);

        View parent = (View) view.getParent();
        if (parent != null) {
            parent.setBackgroundColor(android.graphics.Color.TRANSPARENT);
            try {
                BottomSheetBehavior<View> behavior = BottomSheetBehavior.from(parent);
                behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
                behavior.setSkipCollapsed(true);
            } catch (Exception ignored) { }
        }

        ImageButton btnClose = view.findViewById(R.id.btn_close_policy);
        MaterialButton btnGotIt = view.findViewById(R.id.btn_got_it);
        if (btnClose != null) btnClose.setOnClickListener(v -> dialog.dismiss());
        if (btnGotIt != null) btnGotIt.setOnClickListener(v -> dialog.dismiss());

        dialog.show();
    }
}
