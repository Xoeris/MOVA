package com.xoeris.android.app.mova.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/**
 * Draws the outer ring with the top speech-bubble indicator pointer and dashed emoji arc.
 */
public class MoodDialOuterRingView extends View {

    private final Paint solidRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dashedArcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pointerFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final RectF outerBounds = new RectF();
    private final RectF dashedBounds = new RectF();
    private final Path pointerPath = new Path();

    private int ringColor = Color.parseColor("#E040FB"); // Magenta accent
    private int dashedColor = Color.parseColor("#50AEAEB2");

    public MoodDialOuterRingView(Context context) {
        super(context);
        init();
    }

    private void init() {
        float density = getResources().getDisplayMetrics().density;

        solidRingPaint.setStyle(Paint.Style.STROKE);
        solidRingPaint.setStrokeWidth(3f * density);
        solidRingPaint.setColor(ringColor);

        dashedArcPaint.setStyle(Paint.Style.STROKE);
        dashedArcPaint.setStrokeWidth(1.5f * density);
        dashedArcPaint.setColor(dashedColor);
        dashedArcPaint.setPathEffect(new DashPathEffect(new float[]{4f * density, 4f * density}, 0));

        tickPaint.setStyle(Paint.Style.STROKE);
        tickPaint.setStrokeWidth(2f * density);
        tickPaint.setColor(ringColor);

        pointerFillPaint.setStyle(Paint.Style.FILL);
        pointerFillPaint.setColor(ringColor);
    }

    public void setRingColor(int color) {
        this.ringColor = color;
        solidRingPaint.setColor(color);
        pointerFillPaint.setColor(color);
        tickPaint.setColor(color);
        invalidate();
    }

    public void setDashedColor(int color) {
        this.dashedColor = color;
        dashedArcPaint.setColor(color);
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        float density = getResources().getDisplayMetrics().density;
        float ringPad = 28f * density;
        outerBounds.set(ringPad, ringPad, w - ringPad, h - ringPad);

        float dashedPad = 8f * density;
        dashedBounds.set(dashedPad, dashedPad, w - dashedPad, h - dashedPad);

        // Build top indicator pointer tip pointing to top badge
        pointerPath.reset();
        float cx = w / 2f;
        float cy = ringPad;
        pointerPath.moveTo(cx - 7f * density, cy);
        pointerPath.lineTo(cx, cy - 10f * density);
        pointerPath.lineTo(cx + 7f * density, cy);
        pointerPath.close();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        float density = getResources().getDisplayMetrics().density;
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float r = outerBounds.width() / 2f;

        // 1. Dashed upper arc for emoji orbit (-160° to -20°)
        canvas.drawArc(dashedBounds, -160f, 140f, false, dashedArcPaint);

        // 2. Solid circular perimeter ring
        canvas.drawOval(outerBounds, solidRingPaint);

        // 3. Top pointer tip
        canvas.drawPath(pointerPath, pointerFillPaint);

        // 4. Directional outward tick marks at 4 cardinal positions
        float tickLen = 6f * density;
        // Top
        canvas.drawLine(cx, cy - r, cx, cy - r - tickLen, tickPaint);
        // Bottom
        canvas.drawLine(cx, cy + r, cx, cy + r + tickLen, tickPaint);
        // Left
        canvas.drawLine(cx - r, cy, cx - r - tickLen, cy, tickPaint);
        // Right
        canvas.drawLine(cx + r, cy, cx + r + tickLen, cy, tickPaint);
    }
}
