package com.coint.economy.client.mui;

import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.view.View;

/**
 * Currency movement chart for the dashboard.
 *
 * <p>Draws the grid + gradient area + cyan polyline + dots from the server snapshot series.
 * The values are normalized per visible window, so the curve stays readable whether the
 * economy has 3 transactions or 300k. Call {@link #setSeries(long[])} with raw ledger values
 * and {@link #setVisiblePoints(int)} for the range chips (0 = whole series).</p>
 */
public final class ChartView extends View {
    private final Paint grid = new Paint();
    private final Paint area = new Paint();
    private final Paint line = new Paint();
    private final Paint dots = new Paint();
    private final float scale;

    private long[] series = new long[0];
    private float[] norm = new float[0];
    private int visiblePoints;

    public ChartView(Context ctx, float scale) {
        this(ctx, scale, null);
    }

    public ChartView(Context ctx, float scale, long[] series) {
        super(ctx);
        this.scale = scale;

        grid.setColor(0xFF1C3768);
        grid.setStyle(Paint.STROKE);
        grid.setStrokeWidth(Math.max(1F, scale));

        area.setColor(0x554169F5);
        area.setStyle(Paint.FILL);

        line.setColor(0xFF62D7FF);
        line.setStyle(Paint.STROKE);
        line.setStrokeWidth(Math.max(2F, 2F * scale));
        line.setAntiAlias(true);

        dots.setColor(0xFF62D7FF);
        dots.setStyle(Paint.FILL);
        dots.setStrokeWidth(Math.max(2F, 2.2F * scale));
        dots.setStrokeCap(Paint.CAP_ROUND);

        setSeries(series);
    }

    /** Raw values, oldest → newest. Normalization happens here, not on the server. */
    public void setSeries(long[] values) {
        this.series = values == null ? new long[0] : values;
        normalize();
        invalidate();
    }

    /** Number of trailing points to show; {@code <= 0} or larger than the series shows all. */
    public void setVisiblePoints(int points) {
        this.visiblePoints = points;
        normalize();
        invalidate();
    }

    public int pointCount() {
        return series.length;
    }

    private void normalize() {
        int n = series.length;
        if (n < 2) {
            norm = new float[0];
            return;
        }
        int start = visiblePoints > 0 ? Math.max(0, n - visiblePoints) : 0;
        int count = n - start;
        long min = Long.MAX_VALUE;
        long max = Long.MIN_VALUE;
        for (int i = start; i < n; i++) {
            long v = series[i];
            if (v < min) min = v;
            if (v > max) max = v;
        }
        norm = new float[count];
        if (max == min) {
            for (int i = 0; i < count; i++) norm[i] = 0.55F;
            return;
        }
        float span = (float) (max - min);
        for (int i = 0; i < count; i++) {
            // 0.08..0.92 keeps the line off the card edges.
            norm[i] = 0.08F + (float) (series[start + i] - min) / span * 0.84F;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        // 5 horizontal + 6 vertical grid lines
        for (int i = 0; i <= 4; i++) {
            float y = (h - 1) * i / 4F;
            canvas.drawLine(0F, y, w, y, grid);
        }
        for (int i = 0; i <= 5; i++) {
            float x = (w - 1) * i / 5F;
            canvas.drawLine(x, 0F, x, h, grid);
        }

        int n = norm.length;
        if (n < 2) {
            // No history yet: a calm flat line so the card still looks alive.
            float y = h * 0.55F;
            canvas.drawLine(0F, y, w, y, line);
            return;
        }

        float[] pts = new float[n * 2];
        for (int i = 0; i < n; i++) {
            pts[i * 2] = (w - 1) * i / (float) (n - 1);
            pts[i * 2 + 1] = (h - 1) * (1F - norm[i]);
        }

        // gradient-ish area: translucent vertical columns under the curve
        for (int i = 0; i < n - 1; i++) {
            float top = Math.min(pts[i * 2 + 1], pts[i * 2 + 3]);
            canvas.drawRect(pts[i * 2], top, pts[i * 2 + 2] + 1F, h, area);
        }

        // connected polyline: drawLines consumes point pairs, so duplicate join points
        float[] segments = new float[(n - 1) * 4];
        for (int i = 0; i < n - 1; i++) {
            int o = i * 4;
            segments[o] = pts[i * 2];
            segments[o + 1] = pts[i * 2 + 1];
            segments[o + 2] = pts[i * 2 + 2];
            segments[o + 3] = pts[i * 2 + 3];
        }
        canvas.drawLines(segments, 0, segments.length, false, line);
        canvas.drawPoints(pts, dots);
    }
}
