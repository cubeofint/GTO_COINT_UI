package com.coint.ui.client.mui;

import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.view.View;

/**
 * Balance history sparkline for the wallet tab.
 *
 * <p>Values are raw milli-gluon balances; the view normalises them and draws a glowing polyline
 * with a bright head dot. No text and no path filling (ModernUI Canvas has no drawPath): axis
 * labels are separate TextViews so they follow the user's font like everything else.</p>
 */
public final class BalanceChartView extends View {
    private static final int LINE = 0xFF62D7FF;
    private static final int GRID = 0x1A8FA4C8;
    /** Plot insets inside the card: left aligns with the title, right hugs the frame. */
    private static final float PAD_LEFT = 16F;
    private static final float PAD_RIGHT = 8F;

    private final Paint linePaint = new Paint();
    private final Paint glowPaint = new Paint();
    private final Paint gridPaint = new Paint();
    private final Paint dotPaint = new Paint();
    private final Paint haloPaint = new Paint();
    private final Paint dashPaint = new Paint();

    private float[] values = new float[0];
    private long[] times = new long[0];
    private int hoverIndex = -1;
    private float reveal = 1F;
    private icyllis.modernui.animation.ValueAnimator revealAnim;

    public BalanceChartView(Context context) {
        super(context);
        setClickable(false);
        setFocusable(false);

        linePaint.setAntiAlias(true);
        linePaint.setColor(LINE);
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(2.2F);

        glowPaint.setAntiAlias(true);
        glowPaint.setColor(0x3362D7FF);
        glowPaint.setStyle(Paint.Style.STROKE);
        glowPaint.setStrokeWidth(7F);

        gridPaint.setAntiAlias(false);
        gridPaint.setColor(GRID);
        gridPaint.setStrokeWidth(1F);
        gridPaint.setStyle(Paint.Style.STROKE);

        dotPaint.setAntiAlias(true);
        dotPaint.setColor(0xFFFFFFFF);
        dotPaint.setStyle(Paint.Style.FILL);

        haloPaint.setAntiAlias(true);
        haloPaint.setColor(0x4462D7FF);
        haloPaint.setStyle(Paint.Style.FILL);

        dashPaint.setAntiAlias(false);
        dashPaint.setColor(0x66A9BEE2);
        dashPaint.setStyle(Paint.Style.STROKE);
        dashPaint.setStrokeWidth(1.2F);
    }

    /** @param series balances in gluons; {@code stamps} matching epoch millis per point */
    public void setSeries(float[] series, long[] stamps) {
        float[] nextValues = series == null ? new float[0] : series;
        long[] nextTimes = stamps == null ? new long[0] : stamps;
        boolean same = nextValues.length == values.length && nextTimes.length == times.length;
        if (same) {
            for (int i = 0; i < nextValues.length && same; i++) {
                if (nextValues[i] != values[i] || nextTimes[i] != times[i]) same = false;
            }
        }
        values = nextValues;
        times = nextTimes;
        if (hoverIndex >= values.length) hoverIndex = -1;
        if (revealAnim != null) revealAnim.cancel();
        if (same) {
            invalidate();
            return;
        }
        if (com.coint.ui.client.ClientPrefs.motionFx() && values.length > 1) {
            reveal = 0F;
            revealAnim = icyllis.modernui.animation.ValueAnimator.ofFloat(0F, 1F);
            revealAnim.setDuration(520L);
            revealAnim.addUpdateListener(a -> {
                reveal = (float) a.getAnimatedValue();
                invalidate();
            });
            revealAnim.start();
        } else {
            reveal = 1F;
        }
        invalidate();
    }

    /** Point under a local x coordinate, or -1 when there is nothing to show. */
    public int indexAt(float x) {
        if (values.length == 0) return -1;
        if (values.length == 1) return 0;
        float plotLeft = PAD_LEFT;
        float plotW = Math.max(1F, getWidth() - PAD_RIGHT - plotLeft);
        int index = Math.round((x - plotLeft) / plotW * (values.length - 1));
        return Math.max(0, Math.min(values.length - 1, index));
    }

    /** Balance at a point, in gluons. */
    public float valueAt(int index) {
        return (index >= 0 && index < values.length) ? values[index] : 0F;
    }

    /** Epoch millis of a point, 0 when unknown. */
    public long timeAt(int index) {
        return (index >= 0 && index < times.length) ? times[index] : 0L;
    }

    /** Highlights a point with a vertical guide and a ring; -1 clears it. */
    public void setHoverIndex(int index) {
        if (hoverIndex == index) return;
        hoverIndex = index;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 2F || h <= 2F) return;

        // grid: hairlines both ways so the numbers are easy to read off
        float plotLeft = PAD_LEFT;
        float plotRight = w - PAD_RIGHT;
        float plotW = Math.max(1F, plotRight - plotLeft);
        for (int i = 0; i <= 3; i++) {
            float y = h * i / 3F;
            c.drawLine(plotLeft, y, plotRight, y, gridPaint);
            float x = plotLeft + plotW * i / 3F;
            c.drawLine(x, 0F, x, h, gridPaint);
        }
        if (values.length < 2) return;

        float min = Float.MAX_VALUE;
        float max = -Float.MAX_VALUE;
        for (float v : values) {
            min = Math.min(min, v);
            max = Math.max(max, v);
        }
        float span = max - min;
        if (span < 1F) {
            span = 1F;   // flat balance: keep the line in the middle
            min -= 0.5F;
        }
        float pad = span * 0.12F;
        min -= pad;
        span += pad * 2F;

        float[] pts = new float[values.length * 2];
        for (int i = 0; i < values.length; i++) {
            pts[i * 2] = plotLeft + plotW * i / (float) (values.length - 1);
            pts[i * 2 + 1] = h - (values[i] - min) / span * h;
        }
        // Segment by segment: ModernUI's drawLines stride is unreliable here and produced dashes.
        float reached = (values.length - 1) * reveal;
        int full = Math.min(values.length - 1, (int) Math.floor(reached));
        float part = Math.max(0F, reached - full);
        for (int i = 1; i <= full; i++) {
            c.drawLine(pts[i * 2 - 2], pts[i * 2 - 1], pts[i * 2], pts[i * 2 + 1], glowPaint);
        }
        if (part > 0F && full + 1 < values.length) {
            float x = pts[full * 2] + (pts[full * 2 + 2] - pts[full * 2]) * part;
            float y = pts[full * 2 + 1] + (pts[full * 2 + 3] - pts[full * 2 + 1]) * part;
            c.drawLine(pts[full * 2], pts[full * 2 + 1], x, y, glowPaint);
        }
        for (int i = 1; i <= full; i++) {
            c.drawLine(pts[i * 2 - 2], pts[i * 2 - 1], pts[i * 2], pts[i * 2 + 1], linePaint);
        }
        if (part > 0F && full + 1 < values.length) {
            float x = pts[full * 2] + (pts[full * 2 + 2] - pts[full * 2]) * part;
            float y = pts[full * 2 + 1] + (pts[full * 2 + 3] - pts[full * 2 + 1]) * part;
            c.drawLine(pts[full * 2], pts[full * 2 + 1], x, y, linePaint);
        }

        float lastX = pts[full * 2];
        float lastY = pts[full * 2 + 1];
        if (part > 0F && full + 1 < values.length) {
            lastX += (pts[full * 2 + 2] - pts[full * 2]) * part;
            lastY += (pts[full * 2 + 3] - pts[full * 2 + 1]) * part;
        }

        // dashed guide to the right edge: marks the current balance level
        for (float x = lastX + 2F; x < plotRight; x += 7.5F) {
            c.drawLine(x, lastY, Math.min(x + 4F, plotRight), lastY, dashPaint);
        }

        c.drawCircle(lastX, lastY, 7F, haloPaint);
        c.drawCircle(lastX, lastY, 3.5F, dotPaint);

        // hovered point: vertical guide + ring so the tooltip has a visible anchor
        if (hoverIndex >= 0 && hoverIndex < values.length) {
            float hx = plotLeft + plotW * hoverIndex / (float) Math.max(1, values.length - 1);
            float hy = h - (values[hoverIndex] - min) / span * h;
            for (float y = 0F; y < h; y += 7.5F) {
                c.drawLine(hx, y, hx, Math.min(y + 4F, h), dashPaint);
            }
            c.drawCircle(hx, hy, 5F, linePaint);
        }
    }
}
