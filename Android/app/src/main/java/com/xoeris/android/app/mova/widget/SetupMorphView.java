package com.xoeris.android.app.mova.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/**
 * One soft shape shared by every setup page. Its outline morphs with the pager position and a
 * small line symbol cross-fades inside it. It only moves when the user moves.
 */
public class SetupMorphView extends View {
    private static final int POINTS = 120;
    // Per page: number of lobes, lobe depth, rotation in radians.
    private static final float[][] SHAPES = {
            {2, .05f, 0f}, {5, .07f, .3f}, {3, .09f, .5f}, {6, .05f, 0f},
            {0, 0f, 0f}, {4, .08f, .78f}, {3, .06f, 1.6f}, {8, .04f, .2f}};

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final int accent;
    private final int ink;
    private float position;

    public SetupMorphView(Context context, int accent, int ink) {
        super(context);
        this.accent = accent;
        this.ink = ink;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    public void setPosition(float position) {
        this.position = Math.max(0f, Math.min(SHAPES.length - 1, position));
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float r = Math.min(getWidth(), getHeight()) * .38f;
        int from = (int) Math.floor(position);
        int to = Math.min(SHAPES.length - 1, from + 1);
        float f = position - from;

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(accent);
        paint.setAlpha(34);
        blob(c, cx, cy, r * 1.22f, from, to, f, .35f);
        paint.setAlpha(70);
        blob(c, cx, cy, r, from, to, f, 0f);

        symbol(c, from, cx, cy, r * .5f, 1f - f);
        if (to != from) symbol(c, to, cx, cy, r * .5f, f);
    }

    private float radius(float[] shape, double angle, float turn) {
        return 1f + shape[1] * (float) Math.cos(shape[0] * (angle + shape[2] + turn));
    }

    private void blob(Canvas c, float cx, float cy, float r, int from, int to, float f, float turn) {
        path.reset();
        for (int i = 0; i <= POINTS; i++) {
            double angle = Math.PI * 2 * i / POINTS;
            float k = radius(SHAPES[from], angle, turn) * (1f - f) + radius(SHAPES[to], angle, turn) * f;
            float x = cx + (float) Math.cos(angle) * r * k;
            float y = cy + (float) Math.sin(angle) * r * k;
            if (i == 0) path.moveTo(x, y);
            else path.lineTo(x, y);
        }
        path.close();
        c.drawPath(path, paint);
    }

    /** Pages: name, discovery, areas, routines, focus, mood check-in, notifications, ready. */
    private void symbol(Canvas c, int page, float cx, float cy, float s, float alpha) {
        if (alpha <= .01f) return;
        c.save();
        float scale = .75f + .25f * alpha;
        c.scale(scale, scale, cx, cy);
        paint.setColor(ink);
        paint.setAlpha((int) (255 * alpha));
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(s * .13f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        path.reset();
        switch (page) {
            case 0: // person
                c.drawCircle(cx, cy - s * .4f, s * .34f, paint);
                c.drawArc(cx - s * .7f, cy + s * .15f, cx + s * .7f, cy + s * 1.35f, 180, 180, false, paint);
                break;
            case 1: // compass
                c.drawCircle(cx, cy, s * .85f, paint);
                path.moveTo(cx + s * .36f, cy - s * .36f);
                path.lineTo(cx + s * .1f, cy + s * .1f);
                path.lineTo(cx - s * .36f, cy + s * .36f);
                path.lineTo(cx - s * .1f, cy - s * .1f);
                path.close();
                c.drawPath(path, paint);
                break;
            case 2: // four areas
                for (int i = 0; i < 4; i++) {
                    float x = cx + (i % 2 == 0 ? -s * .75f : s * .12f);
                    float y = cy + (i < 2 ? -s * .75f : s * .12f);
                    c.drawRoundRect(x, y, x + s * .63f, y + s * .63f, s * .18f, s * .18f, paint);
                }
                break;
            case 3: // repeat
                c.drawArc(cx - s * .75f, cy - s * .75f, cx + s * .75f, cy + s * .75f, 25, 290, false, paint);
                path.moveTo(cx + s * .42f, cy - s * .72f);
                path.lineTo(cx + s * .62f, cy - s * .45f);
                path.lineTo(cx + s * .28f, cy - s * .34f);
                c.drawPath(path, paint);
                break;
            case 4: // timer
                c.drawCircle(cx, cy + s * .1f, s * .75f, paint);
                c.drawLine(cx, cy + s * .1f, cx, cy - s * .35f, paint);
                c.drawLine(cx, cy + s * .1f, cx + s * .3f, cy + s * .1f, paint);
                c.drawLine(cx - s * .2f, cy - s * .92f, cx + s * .2f, cy - s * .92f, paint);
                break;
            case 5: // calm face
                c.drawCircle(cx, cy, s * .85f, paint);
                c.drawPoint(cx - s * .3f, cy - s * .2f, paint);
                c.drawPoint(cx + s * .3f, cy - s * .2f, paint);
                c.drawArc(cx - s * .38f, cy - s * .15f, cx + s * .38f, cy + s * .42f, 25, 130, false, paint);
                break;
            case 6: // bell
                path.moveTo(cx - s * .75f, cy + s * .42f);
                path.quadTo(cx - s * .5f, cy + s * .22f, cx - s * .5f, cy - s * .15f);
                path.cubicTo(cx - s * .5f, cy - s * .95f, cx + s * .5f, cy - s * .95f, cx + s * .5f, cy - s * .15f);
                path.quadTo(cx + s * .5f, cy + s * .22f, cx + s * .75f, cy + s * .42f);
                path.close();
                c.drawPath(path, paint);
                c.drawArc(cx - s * .2f, cy + s * .45f, cx + s * .2f, cy + s * .8f, 0, 180, false, paint);
                break;
            default: // check
                path.moveTo(cx - s * .6f, cy);
                path.lineTo(cx - s * .15f, cy + s * .45f);
                path.lineTo(cx + s * .65f, cy - s * .4f);
                c.drawPath(path, paint);
                break;
        }
        c.restore();
        paint.setStyle(Paint.Style.FILL);
    }
}
