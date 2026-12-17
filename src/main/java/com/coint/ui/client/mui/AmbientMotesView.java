package com.coint.ui.client.mui;

import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.view.View;

import java.util.Random;

/**
 * Sparse glowing dust motes drifting upwards inside the panel, tinted with the active tab accent.
 * Very low alpha and few particles: adds life to empty glass areas without hurting readability.
 */
public final class AmbientMotesView extends View {
    private static final int COUNT = 30;
    private static final long FRAME_MS = 50L;
    private static final float PERIOD_MS = 22000F;

    private final Paint paint = new Paint();
    private final float[] seedX = new float[COUNT];
    private final float[] seedY = new float[COUNT];
    private final float[] size = new float[COUNT];
    private final float[] speed = new float[COUNT];
    private int accent = 0xFF62D7FF;
    private float phase;
    private final Runnable tick = this::tick;

    public AmbientMotesView(Context context) {
        super(context);
        paint.setAntiAlias(true);
        setClickable(false);
        setFocusable(false);
        Random random = new Random(0xC017A110L);
        for (int i = 0; i < COUNT; i++) {
            seedX[i] = random.nextFloat();
            seedY[i] = random.nextFloat();
            size[i] = 0.8F + random.nextFloat() * 1.5F;
            speed[i] = 0.35F + random.nextFloat() * 0.75F;
        }
    }

    public void setAccent(int color) {
        this.accent = color;
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        removeCallbacks(tick);
        postOnAnimationDelayed(tick, FRAME_MS);
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(tick);
        super.onDetachedFromWindow();
    }

    private void tick() {
        if (!isAttachedToWindow()) return;
        if (com.coint.ui.client.ClientPrefs.ambientFx()) {
            if (isShown()) {
                phase = (System.currentTimeMillis() % (long) PERIOD_MS) / PERIOD_MS;
                invalidate();
            }
            postOnAnimationDelayed(tick, FRAME_MS);
        } else {
            postOnAnimationDelayed(tick, 250L);
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0F || h <= 0F) return;
        if (!com.coint.ui.client.ClientPrefs.ambientFx()) return;
        float p = com.coint.ui.client.ClientPrefs.motionFx() ? phase : 0.15F;

        for (int i = 0; i < COUNT; i++) {
            float t = p * (0.35F + speed[i] * 0.65F);
            float y = ((seedY[i] - t) % 1F + 1F) % 1F * h;
            float x = seedX[i] * w
                    + (float) Math.sin((p * 6.283185F * (0.5F + speed[i])) + i * 1.9F) * 14F;
            float twinkle = 0.5F + 0.5F * (float) Math.sin(
                    p * 6.283185F * (1.5F + speed[i] * 1.5F) + i * 2.3F);
            int alpha = Math.round(0x06 + 0x24 * twinkle * (0.55F + 0.45F * speed[i]));
            int color = i % 6 == 0 ? 0xFFFFFFFF : accent;
            paint.setColor((Math.min(alpha, 0x40) << 24) | (color & 0x00FFFFFF));
            c.drawCircle(x, y, size[i], paint);
        }
    }
}
