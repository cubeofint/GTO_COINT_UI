package com.coint.ui.client.mui;

import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.graphics.RadialGradient;
import icyllis.modernui.graphics.Shader;
import icyllis.modernui.view.View;

/**
 * Four soft accent lights in the panel corners; they wake up while the cursor is over the panel.
 *
 * <p>Every light is drawn as a full-size rounded rect with a corner-centred radial shader, so the
 * glow stays inside the panel silhouette and never leaves square corners.</p>
 */
public final class CornerGlowView extends View {
    private final Paint paint = new Paint();
    private int accent = 0xFF62D7FF;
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
        if (!com.coint.ui.client.ClientPrefs.motionFx()) {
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
    protected boolean dispatchHoverEvent(icyllis.modernui.view.MotionEvent event) {
        return false;
    }

    @Override
    public boolean dispatchTouchEvent(icyllis.modernui.view.MotionEvent event) {
        return false;
    }

    private float cachedW = -1F, cachedH = -1F, cachedR = -1F;
    private int cachedAccent;
    private RadialGradient[] glows;

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0F || h <= 0F) return;
        if (!com.coint.ui.client.ClientPrefs.motionFx()) {
            amount = 0F;
            return;
        }
        amount += (target - amount) * 0.12F;
        if (amount < 0.01F) return;

        if (glows == null || w != cachedW || h != cachedH || radius != cachedR
                || accent != cachedAccent) {
            cachedW = w;
            cachedH = h;
            cachedR = radius;
            cachedAccent = accent;
            float glowRadius = Math.min(w, h) * 0.42F;
            int inner = (0x1E << 24) | (accent & 0x00FFFFFF);
            int[] colors = {inner, accent & 0x00FFFFFF};
            float[] stops = {0F, 1F};
            glows = new RadialGradient[]{
                    new RadialGradient(0F, 0F, glowRadius, colors, stops, Shader.TileMode.CLAMP, null),
                    new RadialGradient(w, 0F, glowRadius, colors, stops, Shader.TileMode.CLAMP, null),
                    new RadialGradient(0F, h, glowRadius, colors, stops, Shader.TileMode.CLAMP, null),
                    new RadialGradient(w, h, glowRadius, colors, stops, Shader.TileMode.CLAMP, null)
            };
        }
        paint.setAlpha(Math.round(255F * Math.min(1F, amount)));
        for (RadialGradient glow : glows) {
            paint.setShader(glow);
            c.drawRoundRect(0F, 0F, w, h, radius, paint);
        }
        paint.setShader(null);
        paint.setAlpha(255);
        if (amount < 0.99F || target > 0.01F) postInvalidateOnAnimation();
    }
}
