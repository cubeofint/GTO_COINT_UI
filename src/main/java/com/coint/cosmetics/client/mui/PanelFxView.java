package com.coint.cosmetics.client.mui;

import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.graphics.RadialGradient;
import icyllis.modernui.graphics.Shader;
import icyllis.modernui.view.View;

import java.util.Random;

/**
 * Panel atmosphere: a soft vignette plus a barely visible film grain
 * (ported from COINT UI's {@code PanelFxView}).
 * <p>
 * Grain points are pre-computed once, so a frame costs a couple of hundred tiny fills.
 * Static — no animation loop.</p>
 */
public final class PanelFxView extends View {
    private static final int GRAIN_POINTS = 260;

    private final Paint paint = new Paint();
    private final float[] grain = new float[GRAIN_POINTS * 2];
    private float radius = 32F;

    public PanelFxView(Context context) {
        super(context);
        paint.setAntiAlias(false);
        setClickable(false);
        setFocusable(false);
        Random random = new Random(0xC017C0DEL);
        for (int i = 0; i < GRAIN_POINTS; i++) {
            grain[i * 2] = random.nextFloat();
            grain[i * 2 + 1] = random.nextFloat();
        }
    }

    /** Must match the panel corner radius so the overlay never shows square corners. */
    public void setCornerRadius(float radius) {
        this.radius = Math.max(0F, radius);
        invalidate();
    }

    /** Never steal hover or clicks from the content above. */
    @Override
    protected boolean dispatchHoverEvent(icyllis.modernui.view.MotionEvent event) {
        return false;
    }

    @Override
    public boolean dispatchTouchEvent(icyllis.modernui.view.MotionEvent event) {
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
            return;
        }

        // vignette: transparent centre, dark edges
        paint.setShader(new RadialGradient(w / 2F, h * 0.42F, Math.max(w, h) * 0.72F,
                new int[]{0x00000000, 0x00000000, 0x5A000000},
                new float[]{0F, 0.55F, 1F}, Shader.TileMode.CLAMP, null));
        c.drawRoundRect(0F, 0F, w, h, radius, paint);
        paint.setShader(null);

        float dot = Math.max(1F, w / 1000F);
        paint.setColor(0x12FFFFFF);
        for (int i = 0; i < GRAIN_POINTS; i++) {
            float x = grain[i * 2] * w;
            float y = grain[i * 2 + 1] * h;
            if (outsideRounded(x, y, w, h, radius)) {
                continue;
            }
            c.drawRect(x, y, x + dot, y + dot, paint);
        }
    }

    private static boolean outsideRounded(float x, float y, float w, float h, float r) {
        if (r <= 0F) {
            return false;
        }
        float cx = Math.min(Math.max(x, r), w - r);
        float cy = Math.min(Math.max(y, r), h - r);
        float dx = x - cx;
        float dy = y - cy;
        return dx * dx + dy * dy > r * r;
    }
}
