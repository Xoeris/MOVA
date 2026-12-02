package com.xoeris.android.app.mova.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

public class ReticleDimOverlayView extends View {

    private final Paint dimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private RadialGradient radialGradient;
    private final Matrix gradientMatrix = new Matrix();

    public ReticleDimOverlayView(Context context) {
        super(context);
    }

    public ReticleDimOverlayView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w > 0 && h > 0) {
            float cx = w / 2f;
            float cy = h / 2f;
            float radius = Math.min(w, h) * 0.58f;

            // Subtle, lower-opacity feathered soft vignette dim (~40-55% max dim opacity)
            int[] colors = new int[]{
                    Color.parseColor("#00000000"), // 100% Clear center reticle
                    Color.parseColor("#00000000"), // Reticle inner boundary
                    Color.parseColor("#30000000"), // Soft feather transition start
                    Color.parseColor("#70000000"), // Subtle dark dim (44% opacity)
                    Color.parseColor("#90000000")  // Gentle outer dim mask (56% opacity)
            };
            float[] stops = new float[]{0.0f, 0.35f, 0.52f, 0.78f, 1.0f};

            radialGradient = new RadialGradient(cx, cy, radius, colors, stops, Shader.TileMode.CLAMP);

            // Lower height scale (1.28x Y-scale instead of full screen ratio) for a natural face oval ratio
            gradientMatrix.reset();
            gradientMatrix.setScale(1.0f, 1.28f, cx, cy);
            radialGradient.setLocalMatrix(gradientMatrix);

            dimPaint.setShader(radialGradient);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (getWidth() > 0 && getHeight() > 0) {
            canvas.drawRect(0, 0, getWidth(), getHeight(), dimPaint);
        }
    }
}
