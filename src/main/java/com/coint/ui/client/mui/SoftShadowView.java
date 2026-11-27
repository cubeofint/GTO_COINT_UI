package com.coint.ui.client.mui;

import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.graphics.RadialGradient;
import icyllis.modernui.graphics.Shader;
import icyllis.modernui.view.View;

/** Soft elliptical shadow used under item icons on hover. */
public final class SoftShadowView extends View {
    private final Paint paint = new Paint();
    private float strength;

    public SoftShadowView(Context context) {
        super(context);
        paint.setAntiAlias(true);
        setClickable(false);
        setFocusable(false);
    }

    public void setStrength(float value) {
        strength = Math.max(0F, Math.min(1F, value));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0F || h <= 0F || strength < 0.01F) return;
        int inner = (Math.round(0x66 * strength) << 24);
        paint.setShader(new RadialGradient(w / 2F, h / 2F, Math.max(w, h) / 2F,
                new int[]{inner, 0x00000000}, new float[]{0F, 1F},
                Shader.TileMode.CLAMP, null));
        c.drawRoundRect(0F, 0F, w, h, h / 2F, paint);
        paint.setShader(null);
    }
}
