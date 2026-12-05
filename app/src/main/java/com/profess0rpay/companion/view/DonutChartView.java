package com.profess0rpay.companion.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;

public class DonutChartView extends View {

    private final Paint paintStored = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint paintUsed = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint paintError = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint paintEmpty = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final RectF rectF = new RectF();
    private float strokeWidth = 24f;

    private int storedCount = 0;
    private int usedCount = 0;
    private int errorCount = 0;

    public DonutChartView(Context context) {
        super(context);
        init();
    }

    public DonutChartView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public DonutChartView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        paintStored.setStyle(Paint.Style.STROKE);
        paintStored.setColor(Color.parseColor("#2563EB")); // Purple
        paintStored.setStrokeCap(Paint.Cap.BUTT);

        paintUsed.setStyle(Paint.Style.STROKE);
        paintUsed.setColor(Color.parseColor("#08B6E6")); // Cyan
        paintUsed.setStrokeCap(Paint.Cap.BUTT);

        paintError.setStyle(Paint.Style.STROKE);
        paintError.setColor(Color.parseColor("#FF624B")); // Coral Red
        paintError.setStrokeCap(Paint.Cap.BUTT);

        paintEmpty.setStyle(Paint.Style.STROKE);
        paintEmpty.setColor(Color.parseColor("#E2E8F0")); // Light Gray
        paintEmpty.setStrokeCap(Paint.Cap.BUTT);
    }

    public void setData(int stored, int used, int error) {
        this.storedCount = Math.max(0, stored);
        this.usedCount = Math.max(0, used);
        this.errorCount = Math.max(0, error);
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        strokeWidth = Math.min(w, h) * 0.075f;
        paintStored.setStrokeWidth(strokeWidth);
        paintUsed.setStrokeWidth(strokeWidth);
        paintError.setStrokeWidth(strokeWidth);
        paintEmpty.setStrokeWidth(strokeWidth);

        float padding = strokeWidth / 2f + 8f;
        float size = Math.min(w, h); float left = (w - size) / 2f; float top = (h - size) / 2f; rectF.set(left + padding, top + padding, left + size - padding, top + size - padding);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int total = storedCount + usedCount + errorCount;
        if (total == 0) {
            canvas.drawArc(rectF, -89f, 118f, false, paintStored); canvas.drawArc(rectF, 31f, 118f, false, paintError); canvas.drawArc(rectF, 151f, 118f, false, paintUsed);
            return;
        }

        float storedSweep = (float) storedCount / total * 360f;
        float usedSweep = (float) usedCount / total * 360f;
        float errorSweep = (float) errorCount / total * 360f;

        float gap = 6f;
        float currentAngle = -90f;

        if (storedCount > 0) {
            float sweep = Math.max(1f, storedSweep - gap);
            canvas.drawArc(rectF, currentAngle + gap / 2, sweep, false, paintStored);
            currentAngle += storedSweep;
        }

        if (usedCount > 0) {
            float sweep = Math.max(1f, usedSweep - gap);
            canvas.drawArc(rectF, currentAngle + gap / 2, sweep, false, paintUsed);
            currentAngle += usedSweep;
        }

        if (errorCount > 0) {
            float sweep = Math.max(1f, errorSweep - gap);
            canvas.drawArc(rectF, currentAngle + gap / 2, sweep, false, paintError);
        }
    }
}

