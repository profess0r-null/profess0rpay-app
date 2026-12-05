package com.profess0rpay.companion.util;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.os.SystemClock;
import com.google.android.material.snackbar.Snackbar;

/** One in-app message at a time; repeated errors do not queue Android toasts. */
public final class UiFeedback {
    private static Snackbar visible;
    private static String lastMessage = "";
    private static long lastShown;
    public static void show(Context context, String message) {
        Activity activity = null;
        while (context instanceof ContextWrapper) {
            if (context instanceof Activity) { activity = (Activity)context; break; }
            context = ((ContextWrapper)context).getBaseContext();
        }
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        long now = SystemClock.elapsedRealtime();
        if (message.equals(lastMessage) && now - lastShown < 3000) return;
        lastMessage = message; lastShown = now;
        if (visible != null && visible.isShownOrQueued()) {
            visible.setText(message); return;
        }
        Snackbar bar = Snackbar.make(activity.findViewById(android.R.id.content), message, 2400);
        android.view.View navigation = activity.findViewById(com.profess0rpay.companion.R.id.bottom_navigation);
        if (navigation != null) bar.setAnchorView(navigation);
        bar.setAnimationMode(Snackbar.ANIMATION_MODE_FADE);
        bar.setBackgroundTint(0xFF252431); bar.setTextColor(0xFFFFFFFF);
        bar.setTextMaxLines(3);
        bar.addCallback(new Snackbar.Callback() {
            @Override public void onDismissed(Snackbar dismissed, int event) {
                if (visible == dismissed) visible = null;
            }
        });
        visible = bar; bar.show();
    }
    public static void dismiss() {
        if (visible != null) { visible.dismiss(); visible = null; }
    }
}
