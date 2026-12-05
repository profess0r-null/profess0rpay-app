package com.profess0rpay.companion.view;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import androidx.core.graphics.ColorUtils;
import androidx.interpolator.view.animation.FastOutSlowInInterpolator;
import com.google.android.material.switchmaterial.SwitchMaterial;

/** Retains native switch touch/accessibility, with one animated track and thumb. */
public class SmoothSwitch extends SwitchMaterial {
    private Paint paint;
    private float position;
    private ValueAnimator animation;
    public SmoothSwitch(Context context, AttributeSet attrs) {
        super(context, attrs);
        paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        position = isChecked() ? 1f : 0f;
        setMinWidth(dp(52)); setMinHeight(dp(48));
    }
    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    @Override public void setChecked(boolean checked) {
        boolean changed = checked != isChecked();
        super.setChecked(checked);
        if (paint == null || !changed) return;
        if (animation != null) animation.cancel();
        float target = checked ? 1f : 0f;
        if (!isLaidOut() || !isAttachedToWindow()) { position = target; invalidate(); return; }
        animation = ValueAnimator.ofFloat(position, target);
        animation.setDuration(200);
        animation.setInterpolator(new FastOutSlowInInterpolator());
        animation.addUpdateListener(value -> { position = (float)value.getAnimatedValue(); invalidate(); });
        animation.start();
    }
    @Override protected void onDraw(Canvas canvas) {
        if (paint == null) return;
        float width = dp(44), height = dp(26);
        float left = (getWidth() - width) / 2f, top = (getHeight() - height) / 2f;
        paint.setColor(ColorUtils.blendARGB(Color.rgb(205,208,216), Color.rgb(37,99,235), position));
        paint.setAlpha(isEnabled() ? 255 : 120);
        canvas.drawRoundRect(left, top, left + width, top + height, height / 2, height / 2, paint);
        float visual = getLayoutDirection() == LAYOUT_DIRECTION_RTL ? 1f - position : position;
        paint.setColor(Color.WHITE);
        canvas.drawCircle(left + dp(13) + dp(18) * visual, top + height / 2, dp(10), paint);
    }
    @Override public void jumpDrawablesToCurrentState() {
        super.jumpDrawablesToCurrentState();
        if (animation != null) animation.cancel();
        position = isChecked() ? 1f : 0f; invalidate();
    }
    @Override protected void onDetachedFromWindow() {
        if (animation != null) animation.cancel();
        position = isChecked() ? 1f : 0f;
        super.onDetachedFromWindow();
    }
}
