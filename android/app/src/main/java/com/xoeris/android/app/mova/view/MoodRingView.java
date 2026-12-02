package com.xoeris.android.app.mova.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/**
 * Donut / ring chart displaying MOVA's 5-mood distribution with psychology-aligned colors:
 * Happy (Sunny Gold), Calm (MOVA Sky Blue), Tired (Soft Indigo), Anxious (Warning Amber),
 * and Irritated (Vibrant Crimson).
 */
public class MoodRingView extends View {

    public static final int COLOR_HAPPY = Color.parseColor("#FFC93C");
    public static final int COLOR_CALM = Color.parseColor("#38BDF8");
    public static final int COLOR_TIRED = Color.parseColor("#818CF8");
    public static final int COLOR_ANXIOUS = Color.parseColor("#FB923C");
    public static final int COLOR_IRRITATED = Color.parseColor("#EF4444");

    private static final int[] COLORS = {
            COLOR_HAPPY,
            COLOR_CALM,
            COLOR_TIRED,
            COLOR_ANXIOUS,
            COLOR_IRRITATED
    };

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bounds = new RectF();
    private float strokeWidthPx;

    private final float[] weights = {0.25f, 0.25f, 0.20f, 0.15f, 0.15f};

    public MoodRingView(Context context) {
        super(context);
        init();
    }

    private void init() {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.BUTT);
        strokeWidthPx = 24f * getResources().getDisplayMetrics().density;
        paint.setStrokeWidth(strokeWidthPx);
    }

    public void setMoodWeights(float happy, float calm, float tired, float anxious, float irritated) {
        float total = happy + calm + tired + anxious + irritated;
        if (total <= 0f) {
            weights[0] = 0.25f;
            weights[1] = 0.25f;
            weights[2] = 0.20f;
            weights[3] = 0.15f;
            weights[4] = 0.15f;
        } else {
            weights[0] = happy / total;
            weights[1] = calm / total;
            weights[2] = tired / total;
            weights[3] = anxious / total;
            weights[4] = irritated / total;
        }
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        float pad = strokeWidthPx / 2f + 4f;
        bounds.set(pad, pad, w - pad, h - pad);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int activeCount = 0;
        for (float w : weights) {
            if (w > 0.001f) activeCount++;
        }
        if (activeCount == 0) return;

        // No gap when only a single mood is present, clean 4-degree spacing otherwise
        float gap = activeCount > 1 ? 4f : 0f;
        float usableDegrees = 360f - (gap * activeCount);
        float startAngle = -90f;

        for (int i = 0; i < weights.length; i++) {
            if (weights[i] <= 0.001f) continue;
            float sweep = usableDegrees * weights[i];
            paint.setColor(COLORS[i]);
            canvas.drawArc(bounds, startAngle, sweep, false, paint);
            startAngle += sweep + gap;
        }
    }
}
