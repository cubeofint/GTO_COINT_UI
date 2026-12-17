package com.coint.ui.client.mui;

import icyllis.modernui.animation.ValueAnimator;
import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.view.View;

/**
 * Rarity-coloured live layer behind the case reward card: slow rotating light rays, a breathing
 * halo ring, floating sparkles and a diagonal sheen sweep. All shapes are procedural, no textures.
 */
public final class CaseRevealFxView extends View {
    private final Paint paint = new Paint();
    private ValueAnimator anim;
    private float phase;
    private int color = 0xFF62D7FF;
    private boolean running;

    public CaseRevealFxView(Context context) {
        super(context);
        paint.setAntiAlias(true);
        setClickable(false);
        setFocusable(false);
    }

    public void setColor(int value) {
        this.color = value & 0x00FFFFFF;
        invalidate();
    }

    public void start() {
        running = true;
        if (!com.coint.ui.client.ClientPrefs.motionFx()) {
            invalidate();
            return;
        }
        if (anim == null) {
            anim = ValueAnimator.ofFloat(0F, 1F);
            anim.setDuration(9000L);
            anim.setRepeatCount(ValueAnimator.INFINITE);
            anim.addUpdateListener(a -> {
                phase = (float) a.getAnimatedValue();
                if (isShown()) invalidate();
            });
        }
        if (!anim.isRunning()) anim.start();
        invalidate();
    }

    public void stop() {
        running = false;
        if (anim != null) anim.cancel();
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (running && anim != null && com.coint.ui.client.ClientPrefs.motionFx() && !anim.isRunning()) {
            anim.start();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        if (anim != null) anim.cancel();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas c) {
        if (!running) return;
        float w = getWidth();
        float h = getHeight();
        if (w <= 0F || h <= 0F) return;

        boolean motion = com.coint.ui.client.ClientPrefs.motionFx();
        float p = motion ? phase : 0.25F;
        float cx = w * 0.5F;
        float cy = h * 0.5F;
        float min = Math.min(w, h);
        float max = Math.max(w, h);

        // 1. slow rotating rays of rarity colour
        paint.setStyle(Paint.Style.STROKE);
        int rays = 16;
        for (int i = 0; i < rays; i++) {
            double a = Math.toRadians(i * (360.0D / rays) + p * 360.0D);
            float inner = min * 0.17F;
            float outer = max * 0.58F;
            int alpha = i % 2 == 0 ? 0x24 : 0x12;
            paint.setStrokeWidth(i % 2 == 0 ? 4.0F : 2.0F);
            paint.setColor(withAlpha(color, alpha));
            c.drawLine(cx + (float) Math.cos(a) * inner, cy + (float) Math.sin(a) * inner,
                    cx + (float) Math.cos(a) * outer, cy + (float) Math.sin(a) * outer, paint);
        }

        // 2. breathing halo ring
        float pulse = 0.5F + 0.5F * (float) Math.sin(p * Math.PI * 6.0D);
        paint.setStrokeWidth(2.0F);
        paint.setColor(withAlpha(color, Math.round(0x28 + 0x38 * pulse)));
        c.drawCircle(cx, cy, min * (0.40F + 0.03F * pulse), paint);

        // 3. drifting sparkles around the card
        paint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 24; i++) {
            float seedA = rnd(i * 17 + 3);
            float seedB = rnd(i * 31 + 7);
            float seedC = rnd(i * 13 + 5);
            float angle = (float) (seedA * Math.PI * 2.0D
                    + p * Math.PI * 2.0D * (i % 2 == 0 ? 0.35D : -0.26D));
            float rx = w * (0.27F + 0.17F * seedB);
            float ry = h * (0.24F + 0.15F * seedC);
            float x = cx + (float) Math.cos(angle) * rx;
            float y = cy + (float) Math.sin(angle) * ry
                    + (float) Math.sin(p * Math.PI * 4.0D + i) * 5.0F;
            float twinkle = 0.5F + 0.5F * (float) Math.sin(p * Math.PI * 2.0D * (2 + i % 3) + i);
            int alpha = Math.round(0x18 + 0x88 * twinkle);
            paint.setColor(withAlpha(i % 5 == 0 ? 0xFFFFFF : color, alpha));
            float radius = 1.1F + 1.8F * seedB;
            c.drawCircle(x, y, radius, paint);
            if (i % 6 == 0) {
                paint.setStrokeWidth(1.0F);
                c.drawLine(x - radius * 2.4F, y, x + radius * 2.4F, y, paint);
                c.drawLine(x, y - radius * 2.4F, x, y + radius * 2.4F, paint);
            }
        }

        // 4. diagonal glass sheen sweeping across the whole reveal layer
        int save = c.save();
        c.translate(cx, cy);
        c.rotate(-18F);
        float band = Math.min(110.0F, min * 0.28F);
        float total = w + band * 2F;
        float bx = -w * 0.5F - band + p * total;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x0EFFFFFF);
        c.drawRect(bx, -h * 0.5F, bx + band, h * 0.5F, paint);
        paint.setColor(0x0AFFFFFF);
        c.drawRect(bx + band * 0.55F, -h * 0.5F, bx + band * 1.35F, h * 0.5F, paint);
        c.restoreToCount(save);
    }

    private static int withAlpha(int rgb, int alpha) {
        return ((alpha & 0xFF) << 24) | (rgb & 0x00FFFFFF);
    }

    private static float rnd(int seed) {
        int value = seed * 1103515245 + 12345;
        return ((value >>> 16) & 0x7FFF) / 32767F;
    }
}
