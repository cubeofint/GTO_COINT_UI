package com.coint.economy.client.mui;

import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.view.View;

/**
 * Thin pill-shaped progress bar used by the dashboard rows (top players, price shares,
 * movement-by-type). Drawn directly on canvas so the fill width is a fraction of the real
 * measured width — no pre-layout pixel math, no nested weighted views.
 */
public final class BarView extends View {
    private final Paint track = new Paint();
    private final Paint fill = new Paint();
    private float fraction;

    public BarView(Context ctx, float scale) {
        super(ctx);
        track.setColor(0xFF0B1730);
        track.setStyle(Paint.FILL);
        fill.setColor(0xFF3F8CFF);
        fill.setStyle(Paint.FILL);
    }

    public BarView fraction(float value) {
        this.fraction = Math.max(0F, Math.min(1F, value));
        invalidate();
        return this;
    }

    public void setFillColor(int color) {
        fill.setColor(color);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;
        float r = h / 2F;
        canvas.drawRoundRect(0F, 0F, w, h, r, track);
        if (fraction > 0F) {
            float fw = Math.max(h, w * fraction);
            canvas.drawRoundRect(0F, 0F, Math.min(fw, w), h, r, fill);
        }
    }
}
