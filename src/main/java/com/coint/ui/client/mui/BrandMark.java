package com.coint.ui.client.mui;

import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.view.View;

/** The COINT atom mark from the design (white tile, two rings, dark core). */
public final class BrandMark extends View {
    private final Paint fill = new Paint();
    private final Paint stroke = new Paint();

    public BrandMark(Context context) {
        super(context);
        fill.setAntiAlias(true);
        stroke.setAntiAlias(true);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0F || h <= 0F) return;
        float size = Math.min(w, h);
        float k = size / 100F;

        c.save();
        c.translate((w - size) / 2F, (h - size) / 2F);
        c.scale(k, k);

        fill.setStyle(Paint.Style.FILL);
        fill.setColor(0xFFEAF0FF);
        c.drawRoundRect(0F, 0F, 100F, 100F, 24F, fill);

        stroke.setStrokeWidth(5F);
        stroke.setColor(0xFF4169F5);
        c.save();
        c.rotate(-48F, 50F, 50F);
        c.scale(1F, 0.4166F, 50F, 50F);
        c.drawCircle(50F, 50F, 36F, stroke);
        c.restore();

        stroke.setColor(0xFF62D7FF);
        c.save();
        c.rotate(48F, 50F, 50F);
        c.scale(1F, 0.4166F, 50F, 50F);
        c.drawCircle(50F, 50F, 36F, stroke);
        c.restore();

        fill.setColor(0xFF080D1B);
        c.drawRoundRect(42F, 42F, 58F, 58F, 3F, fill);
        fill.setColor(0xFF62D7FF);
        c.drawCircle(50F, 50F, 3F, fill);

        c.restore();
    }
}
