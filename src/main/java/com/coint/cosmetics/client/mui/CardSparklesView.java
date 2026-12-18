package com.coint.cosmetics.client.mui;

import icyllis.modernui.animation.ValueAnimator;
import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.graphics.RadialGradient;
import icyllis.modernui.graphics.Shader;
import icyllis.modernui.view.MotionEvent;
import icyllis.modernui.view.View;

/**
 * Animated golden sparkles drawn over donate cosmetic card art. The warm golden glow behind
 * the item is baked into the card PNG; only the twinkling four-point stars live in code so
 * they can pulse and gently drift without bloating the texture.
 *
 * <p>Sparkle positions/sizes are fractions of the square art area (FIT_CENTER inside the
 * view bounds), so the same overlay fits both the small grid cards and the detail preview.
 * Never steals hover or clicks from the card underneath.</p>
 */
public final class CardSparklesView extends View {
    private static final long PERIOD_MS = 4600L;

    /**
     * x, y (fraction of the square art side), radius (fraction of side), twinkle phase offset,
     * pulses per loop, vertical bob amplitude (fraction of side).
     */
    private static final float[][] SPARKLES = {
            {0.18F, 0.26F, 0.026F, 0.08F, 1.0F, 0.012F},
            {0.24F, 0.63F, 0.020F, 0.36F, 1.0F, 0.016F},
            {0.80F, 0.18F, 0.029F, 0.61F, 1.0F, 0.010F},
            {0.87F, 0.55F, 0.018F, 0.84F, 2.0F, 0.015F},
            {0.16F, 0.44F, 0.023F, 0.50F, 2.0F, 0.012F},
            {0.74F, 0.80F, 0.024F, 0.25F, 1.0F, 0.013F},
            {0.34F, 0.13F, 0.017F, 0.72F, 1.0F, 0.014F},
            {0.50F, 0.88F, 0.021F, 0.92F, 2.0F, 0.010F},
    };

    private final Paint paint = new Paint();
    private ValueAnimator anim;
    private float phase;

    public CardSparklesView(Context context) {
        super(context);
        paint.setAntiAlias(true);
        setClickable(false);
        setFocusable(false);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!UiPrefs.motionFx()) {
            return; // static sparkles, no twinkle
        }
        if (anim == null) {
            anim = ValueAnimator.ofFloat(0F, 1F);
            anim.setDuration(PERIOD_MS);
            anim.setRepeatCount(ValueAnimator.INFINITE);
            anim.addUpdateListener(a -> {
                phase = (float) a.getAnimatedValue();
                invalidate();
            });
        }
        if (!anim.isRunning()) {
            anim.start();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        if (anim != null) {
            anim.cancel();
        }
        super.onDetachedFromWindow();
    }

    /** Never steal hover from the card underneath (the card owns its border hover). */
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
        // ImageView uses FIT_CENTER, so square art is centred inside the (slightly wider/taller) view.
        float side = Math.min(w, h);
        float ox = (w - side) * 0.5F;
        float oy = (h - side) * 0.5F;
        boolean motion = UiPrefs.motionFx();
        float t = phase;

        for (float[] sp : SPARKLES) {
            float x = ox + sp[0] * side;
            float y = oy + sp[1] * side;
            float visibility;
            float scale;
            if (motion) {
                double u = ((t + sp[3]) * sp[4]) % 1.0D;
                float pulse = (float) Math.pow(Math.max(0.0D, Math.sin(Math.PI * u)), 2.2D);
                visibility = 0.10F + 0.90F * pulse;
                scale = 0.70F + 0.42F * pulse;
                y += (float) Math.sin((t * 2.0D + sp[3]) * Math.PI * 2.0D) * sp[5] * side;
            } else {
                // Deterministic still frame when motion FX are disabled in settings.
                visibility = 0.55F + 0.35F * (float) Math.abs(Math.sin((sp[3] * 7.3D + 0.4D) * Math.PI));
                scale = 0.85F + 0.20F * visibility;
            }
            float r = side * sp[2] * scale;
            drawSparkle(c, x, y, r, visibility);
        }
    }

    private void drawSparkle(Canvas c, float x, float y, float r, float v) {
        // Soft warm halo behind the glint.
        float haloR = r * 2.9F;
        int haloInner = (Math.round(0x6E * v) << 24) | 0x00FFE08A;
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new RadialGradient(x, y, haloR,
                new int[]{haloInner, 0x00FFD07A}, new float[]{0F, 1F},
                Shader.TileMode.CLAMP, null));
        c.drawCircle(x, y, haloR, paint);
        paint.setShader(null);

        c.save();
        c.translate(x, y);

        // Main four-point star: two crossed tapered blades.
        paint.setColor((Math.round(236F * v) << 24) | 0x00FFF4CE);
        c.save();
        c.drawRoundRect(-r * 0.11F, -r, r * 0.11F, r, r * 0.11F, paint);
        c.rotate(90F);
        c.drawRoundRect(-r * 0.11F, -r, r * 0.11F, r, r * 0.11F, paint);
        c.restore();

        // Fainter diagonal rays for a richer star silhouette.
        paint.setColor((Math.round(140F * v) << 24) | 0x00FFEEB8);
        c.save();
        c.rotate(45F);
        c.drawRoundRect(-r * 0.06F, -r * 0.70F, r * 0.06F, r * 0.70F, r * 0.06F, paint);
        c.rotate(90F);
        c.drawRoundRect(-r * 0.06F, -r * 0.70F, r * 0.06F, r * 0.70F, r * 0.06F, paint);
        c.restore();

        // Bright white-gold core.
        paint.setColor((Math.round(255F * v) << 24) | 0x00FFFBE8);
        c.drawCircle(0F, 0F, r * 0.24F, paint);

        c.restore();
        paint.setAlpha(255);
    }
}
