package com.xoeris.android.app.mova.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;
import com.xoeris.android.app.mova.database.MoodEntity;
import java.util.ArrayList;
import java.util.List;

public class MoodTrendChartView extends View {

    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path linePath = new Path();
    private final Path fillPath = new Path();

    private List<MoodEntity> moodList = new ArrayList<>();

    public MoodTrendChartView(Context context) {
        super(context);
        init();
    }

    public MoodTrendChartView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(6f);
        linePaint.setColor(Color.parseColor("#38BDF8"));
        linePaint.setStrokeCap(Paint.Cap.ROUND);
        linePaint.setStrokeJoin(Paint.Join.ROUND);

        fillPaint.setStyle(Paint.Style.FILL);

        dotPaint.setStyle(Paint.Style.FILL);
        dotPaint.setColor(Color.parseColor("#38BDF8"));

        textPaint.setColor(Color.parseColor("#8E8E93"));
        textPaint.setTextSize(24f);
        textPaint.setTextAlign(Paint.Align.CENTER);
    }

    public void setMoodData(List<MoodEntity> moods) {
        if (moods != null) {
            this.moodList = moods;
        } else {
            this.moodList = new ArrayList<>();
        }
        invalidate();
    }

    private float getMoodLevelValue(String moodLabel) {
        if (moodLabel == null) return 2.5f;
        switch (moodLabel.toUpperCase()) {
            case "EXCITED_HAPPY":
                return 4.0f;
            case "NEUTRAL":
                return 3.0f;
            case "TIRED_SLEEPY":
                return 2.0f;
            case "ANXIOUS_OVERWHELMED":
                return 1.5f;
            case "IRRITATED_FRUSTRATED":
                return 1.0f;
            default:
                return 2.5f;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int width = getWidth();
        int height = getHeight();

        if (width <= 0 || height <= 0) return;

        int paddingLeft = 40;
        int paddingRight = 40;
        int paddingTop = 40;
        int paddingBottom = 60;

        float chartWidth = width - paddingLeft - paddingRight;
        float chartHeight = height - paddingTop - paddingBottom;

        int pointsCount = Math.max(moodList.size(), 5);

        float stepX = chartWidth / (pointsCount - 1);

        linePath.reset();
        fillPath.reset();

        float[] pointsX = new float[pointsCount];
        float[] pointsY = new float[pointsCount];

        for (int i = 0; i < pointsCount; i++) {
            float levelVal;
            if (i < moodList.size()) {
                levelVal = getMoodLevelValue(moodList.get(i).moodLabel);
            } else {
                levelVal = 2.5f + (float) Math.sin(i) * 0.8f; // fallback smooth dummy curve
            }

            float normY = 1.0f - ((levelVal - 1.0f) / 3.0f); // 1.0..4.0 mapped to 0..1
            pointsX[i] = paddingLeft + (i * stepX);
            pointsY[i] = paddingTop + (normY * chartHeight);

            if (i == 0) {
                linePath.moveTo(pointsX[i], pointsY[i]);
                fillPath.moveTo(pointsX[i], height - paddingBottom);
                fillPath.lineTo(pointsX[i], pointsY[i]);
            } else {
                float prevX = pointsX[i - 1];
                float prevY = pointsY[i - 1];
                float cx = (prevX + pointsX[i]) / 2f;
                linePath.cubicTo(cx, prevY, cx, pointsY[i], pointsX[i], pointsY[i]);
                fillPath.cubicTo(cx, prevY, cx, pointsY[i], pointsX[i], pointsY[i]);
            }
        }

        fillPath.lineTo(pointsX[pointsCount - 1], height - paddingBottom);
        fillPath.close();

        // Fill Gradient
        LinearGradient fillGrad = new LinearGradient(
                0, paddingTop, 0, height - paddingBottom,
                Color.parseColor("#4038BDF8"), Color.parseColor("#0038BDF8"),
                Shader.TileMode.CLAMP
        );
        fillPaint.setShader(fillGrad);
        canvas.drawPath(fillPath, fillPaint);

        // Draw Line
        canvas.drawLine(paddingLeft, height - paddingBottom, width - paddingRight, height - paddingBottom, textPaint);
        canvas.drawPath(linePath, linePaint);

        // Draw Dots & Day labels
        String[] dayLabels = {"Day 1", "Day 2", "Day 3", "Day 4", "Today"};
        for (int i = 0; i < pointsCount; i++) {
            canvas.drawCircle(pointsX[i], pointsY[i], 10f, dotPaint);
            String label = (i < dayLabels.length) ? dayLabels[i] : "D" + (i + 1);
            canvas.drawText(label, pointsX[i], height - 15, textPaint);
        }
    }
}
