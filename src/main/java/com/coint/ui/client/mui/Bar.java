package com.coint.ui.client.mui;

import icyllis.modernui.animation.ValueAnimator;
import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.LinearGradient;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.graphics.Shader;
import icyllis.modernui.view.View;

/** Rounded progress bar with a blue -> cyan gradient, as in the CSS design. */
public final class Bar extends View {
    private float fraction;
    private int trackColor = MuiUi.TRACK;
    private boolean glowHead;
    private boolean pulse;
    private float pulsePhase;
    private ValueAnimator pulseAnim;
    private float sparkPhase;
    private ValueAnimator sparkAnim;
    private final Paint paint = new Paint();

    public Bar(Context context, float fraction) {
        super(context);
        this.fraction = Math.max(0F, Math.min(1F, fraction));
        paint.setAntiAlias(true);
    }

    public void setGlowHead(boolean glowHead) {
        this.glowHead = glowHead;
        invalidate();
    }

    /** Slow breathing glow on the head of the fill. */
    public void setPulse(boolean pulse) {
        if (this.pulse == pulse) return;
        this.pulse = pulse;
        if (pulse) startPulse(); else stopPulse();
    }

    private void startPulse() {
        if (pulseAnim == null) {
            pulseAnim = ValueAnimator.ofFloat(0F, (float) (Math.PI * 2D));
            pulseAnim.setDuration(1600L);
            pulseAnim.setRepeatCount(ValueAnimator.INFINITE);
            pulseAnim.addUpdateListener(a -> {
                pulsePhase = (float) a.getAnimatedValue();
                invalidate();
            });
        }
        if (!pulseAnim.isRunning()) pulseAnim.start();
    }

    private void stopPulse() {
        if (pulseAnim != null) pulseAnim.cancel();
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (pulse) startPulse();
        if (com.coint.ui.client.ClientPrefs.motionFx()) {
            if (sparkAnim == null) {
                sparkAnim = ValueAnimator.ofFloat(0F, (float) (Math.PI * 2D));
                sparkAnim.setDuration(2600L);
                sparkAnim.setRepeatCount(ValueAnimator.INFINITE);
                sparkAnim.addUpdateListener(a -> {
                    sparkPhase = (float) a.getAnimatedValue();
                    invalidate();
                });
            }
            if (!sparkAnim.isRunning()) sparkAnim.start();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        stopPulse();
        if (sparkAnim != null) sparkAnim.cancel();
        super.onDetachedFromWindow();
    }

    public void setFraction(float fraction) {
        this.fraction = Math.max(0F, Math.min(1F, fraction));
        invalidate();
    }

    public void setTrackColor(int color) {
        this.trackColor = color;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0F || h <= 0F) return;
        float r = h / 2F;

        paint.setStyle(Paint.Style.FILL);
        paint.setShader(null);
        paint.setColor(trackColor);
        c.drawRoundRect(0F, 0F, w, h, r, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1F);
        paint.setColor(0x33A9BEE2);
        c.drawRoundRect(0F, 0F, w, h, r, paint);

        float fw = w * fraction;
        if (fw <= 0.5F) return;
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(0F, 0F, Math.max(fw, 1F), 0F,
                new int[]{MuiUi.BLUE, 0xFF3E9DFF, 0xFF9BF4FF}, null,
                Shader.TileMode.CLAMP, null));
        c.drawRoundRect(0F, 0F, fw, h, r, paint);
        paint.setShader(null);

        // travelling spark along the fill, so the bar reads as "alive"
        if (com.coint.ui.client.ClientPrefs.motionFx() && fw > h) {
            float band = Math.max(h * 1.6F, 16F);
            float t = (sparkPhase / (float) (Math.PI * 2D));
            float x = -band + t * (fw + band * 2F);
            paint.setShader(new LinearGradient(x, 0F, x + band, 0F,
                    new int[]{0x00FFFFFF, 0x55FFFFFF, 0x00FFFFFF},
                    new float[]{0F, 0.5F, 1F}, Shader.TileMode.CLAMP, null));
            c.drawRoundRect(0F, 0F, fw, h, r, paint);
            paint.setShader(null);
        }

        if (glowHead) {
            float cx = Math.min(w - r, Math.max(r, fw));
            float cy = h / 2F;
            float breathe = pulse ? 1F + 0.18F * (float) Math.sin(pulsePhase) : 1F;
            // stay inside the bar bounds, otherwise the head is clipped by the view rect
            paint.setColor(0x3362D7FF);
            c.drawCircle(cx, cy, r * 1.55F * breathe, paint);
            paint.setColor(0x8862D7FF);
            c.drawCircle(cx, cy, r * 1.05F * breathe, paint);
            paint.setColor(0xFFFFFFFF);
            c.drawCircle(cx, cy, r * 0.60F, paint);
        }
    }
}
