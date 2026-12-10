package com.coint.ui.client.mui;

import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.graphics.RadialGradient;
import icyllis.modernui.graphics.Shader;
import icyllis.modernui.view.View;

/**
 * Cursor spotlight for cards: a soft radial highlight that follows the mouse.
 * Cheap to draw (one shader, one round-rect) and instantly makes flat cards feel alive.
 */
public final class SpotlightView extends View {
    private final Paint paint = new Paint();
    private final int tint;
    private final float radius;
    private float cx;
    private float cy;
    private float strength;
    private float target;

    public SpotlightView(Context context, int tint, float radius) {
        super(context);
        this.tint = tint;
        this.radius = Math.max(24F, radius);
        paint.setAntiAlias(true);
        setClickable(false);
        setFocusable(false);
    }

    /** Moves the highlight under the cursor (view-local pixels). */
    public void moveTo(float x, float y) {
        cx = x;
        cy = y;
        invalidate();
    }

    /** 0 = hidden, 1 = full highlight; animated by the caller. */
    public void setStrength(float value) {
        target = Math.max(0F, Math.min(1F, value));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0F || h <= 0F) return;
        boolean motion = com.coint.ui.client.ClientPrefs.motionFx();
        if (motion) {
            strength += (target - strength) * 0.25F;
        } else {
            strength = 0F;
        }
        if (!motion || strength < 0.01F) return;

        int alpha = Math.round(0x3C * strength);
        int inner = (alpha << 24) | (tint & 0x00FFFFFF);
        paint.setShader(new RadialGradient(cx, cy, radius,
                new int[]{inner, tint & 0x00FFFFFF}, new float[]{0F, 1F},
                Shader.TileMode.CLAMP, null));
        c.drawRoundRect(0F, 0F, w, h, Math.min(w, h) * 0.12F, paint);
        paint.setShader(null);
        if (strength < 0.99F || target < 0.01F) postInvalidateOnAnimation();
    }
}
