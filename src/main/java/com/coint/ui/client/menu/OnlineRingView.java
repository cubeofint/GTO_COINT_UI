package com.coint.ui.client.menu;

import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.view.View;

/** Small progress ring: online players / slots. */
public final class OnlineRingView extends View {
    private final Paint track = new Paint();
    private final Paint fill = new Paint();
    private int online;
    private int max = 50;
    private boolean known;
    private boolean offline;

    public OnlineRingView(Context context) {
        super(context);
        track.setAntiAlias(true);
        track.setStyle(Paint.Style.STROKE);
        track.setStrokeCap(Paint.Cap.ROUND);
        fill.setAntiAlias(true);
        fill.setStyle(Paint.Style.STROKE);
        fill.setStrokeCap(Paint.Cap.ROUND);
        setClickable(false);
        setFocusable(false);
    }

    public void setOnline(int online, int max, boolean known, boolean offline) {
        this.online = Math.max(0, online);
        this.max = Math.max(1, max);
        this.known = known;
        this.offline = offline;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0F || h <= 0F) return;
        float stroke = Math.max(3F, Math.min(w, h) * 0.075F);
        float cx = w / 2F;
        float cy = h / 2F;
        float r = Math.min(w, h) / 2F - stroke;

        track.setStrokeWidth(stroke);
        track.setColor(known ? 0x332FE18A : offline ? 0x33FF5A6E : 0x557FC8B0);
        c.drawCircle(cx, cy, r, track);

        if (offline) {
            fill.setStrokeWidth(Math.max(2F, stroke * 0.7F));
            fill.setColor(0xCCB25A6A);
            float d = r * 0.42F;
            c.drawLine(cx - d, cy + d, cx + d, cy - d, fill);
            return;
        }

        if (!known) return;
        float ratio = Math.min(1F, online / (float) max);
        if (ratio > 0F) {
            int color = 0xFF2FE18A;
            fill.setStrokeWidth(stroke);
            fill.setColor(color & 0x33FFFFFF);
            fill.setStrokeWidth(stroke * 2.1F);
            c.drawArc(cx, cy, r, -90F, 360F * ratio, fill);
            fill.setStrokeWidth(stroke);
            fill.setColor(color);
            c.drawArc(cx, cy, r, -90F, 360F * ratio, fill);
        }
    }
}
