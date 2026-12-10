package com.coint.cosmetics.client.mui;

import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.graphics.RadialGradient;
import icyllis.modernui.graphics.Shader;
import icyllis.modernui.view.MotionEvent;
import icyllis.modernui.view.View;

/**
 * Four soft accent lights in the panel corners; they wake up while the cursor is over the panel
 * (ported from COINT UI's {@code CornerGlowView}).
 *
 * <p>Every light is a full-size rounded rect with a corner-centred radial shader, so the glow
 * stays inside the panel silhouette and never leaves square corners. Never steals hover.</p>
 */
public final class CornerGlowView extends View {
    private final Paint paint = new Paint();
    private int accent = CosmeticsDesign.ACCENT_CYAN;
    private float radius = 32F;
    private float target;
    private float amount;

    public CornerGlowView(Context context) {
        super(context);
        paint.setAntiAlias(true);
        setClickable(false);
        setFocusable(false);
    }

    public void setAccent(int color) {
        this.accent = color;
        invalidate();
    }

    public void setCornerRadius(float radius) {
        this.radius = Math.max(0F, radius);
        invalidate();
    }

    public void setHovered(boolean hovered) {
        if (!UiPrefs.motionFx()) {
            target = 0F;
            amount = 0F;
            invalidate();
            return;
        }
        target = hovered ? 1F : 0F;
        invalidate();
    }

    /** Never steal hover from the panel content. */
    @Override
    protected boolean dispatchHoverEvent(MotionEvent event) {
        return false;
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        return false;
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0F || h <= 0F) {
            return;
        }
        if (!UiPrefs.motionFx()) {
            amount = 0F;
            return;
        }
        amount += (target - amount) * 0.12F;
        if (amount < 0.01F) {
            return;
        }

        float glowRadius = Math.min(w, h) * 0.42F;
        glow(c, w, h, 0F, 0F, glowRadius);
        glow(c, w, h, w, 0F, glowRadius);
        glow(c, w, h, 0F, h, glowRadius);
        glow(c, w, h, w, h, glowRadius);
        if (amount < 0.99F || target > 0.01F) {
            postInvalidateOnAnimation();
        }
    }

    /** Radial gradient centred at (cx, cy), clipped to the panel's rounded rect. */
    private void glow(Canvas c, float w, float h, float cx, float cy, float glowRadius) {
        int inner = (Math.round(0x1E * amount) << 24) | (accent & 0x00FFFFFF);
        paint.setShader(new RadialGradient(cx, cy, glowRadius,
                new int[]{inner, accent & 0x00FFFFFF}, new float[]{0F, 1F},
                Shader.TileMode.CLAMP, null));
        c.drawRoundRect(0F, 0F, w, h, radius, paint);
        paint.setShader(null);
    }
}
