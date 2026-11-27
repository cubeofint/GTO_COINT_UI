package com.coint.ui.client.mui;

import icyllis.modernui.animation.ValueAnimator;
import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.view.View;

/**
 * Soft breathing halo for the active premium pass card.
 *
 * <p>Drawn <b>inside</b> the card bounds (a rim glow), so it can never be clipped by the tab and
 * never lands on neighbouring cards. Several wide low-alpha rounded-rect strokes fade inwards;
 * the brightness follows a slow sine ("flame breath") with a small secondary flicker on top.</p>
 */
public final class PulseGlowView extends View {
    private static final int LAYERS = 6;
    private static final long PERIOD_MS = 3200L;

    private final Paint paint = new Paint();
    private final int color;
    private final float radius;
    private final float spread;
    private ValueAnimator anim;
    private float phase;

    /**
     * @param color  glow tint, alpha is ignored
     * @param radius corner radius of the card the halo hugs (in px)
     * @param spread how far the halo reaches inwards (in px)
     */
    public PulseGlowView(Context context, int color, float radius, float spread) {
        super(context);
        this.color = color & 0x00FFFFFF;
        this.radius = radius;
        this.spread = Math.max(1F, spread);
        paint.setAntiAlias(true);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!com.coint.ui.client.ClientPrefs.motionFx()) return;   // static rim, no breathing
        if (anim == null) {
            anim = ValueAnimator.ofFloat(0F, 1F);
            anim.setDuration(PERIOD_MS);
            anim.setRepeatCount(ValueAnimator.INFINITE);
            anim.addUpdateListener(a -> {
                phase = (float) a.getAnimatedValue();
                invalidate();
            });
        }
        if (!anim.isRunning()) anim.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (anim != null) anim.cancel();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0F || h <= 0F) return;

        double t = phase * Math.PI * 2D;
        // main breath + slight secondary flicker so it reads as a flame, not a metronome
        float breath = 0.5F + 0.5F * (float) Math.sin(t);
        float flicker = 0.5F + 0.5F * (float) Math.sin(t * 2D + 1.1D);
        float intensity = 0.55F + 0.45F * breath;
        int outer = Math.round((28F + 52F * intensity) * (0.82F + 0.18F * flicker));

        // the rim itself breathes a little: the halo tightens as it dims
        float spreadNow = spread * (0.90F + 0.10F * breath);
        float step = spreadNow / LAYERS;

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(step * 1.2F);
        for (int i = 0; i < LAYERS; i++) {
            float tRing = i / (float) (LAYERS - 1);
            int alpha = Math.round(outer * (0.10F + 0.90F * tRing));
            paint.setColor((alpha << 24) | color);
            float inset = (LAYERS - 1 - i) * step;
            c.drawRoundRect(inset, inset, w - inset, h - inset, radius + inset, paint);
        }
        paint.setAlpha(255);
    }
}
