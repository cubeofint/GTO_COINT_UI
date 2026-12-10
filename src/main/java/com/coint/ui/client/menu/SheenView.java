package com.coint.ui.client.menu;

import icyllis.modernui.animation.ValueAnimator;
import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.LinearGradient;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.graphics.Shader;
import icyllis.modernui.view.View;

/**
 * A slow diagonal light sweep inside the menu panel: glass reflection without a bitmap.
 * Drawn above the panel background and below the content.
 */
public final class SheenView extends View {
    private final Paint paint = new Paint();
    private final float radius;
    private ValueAnimator anim;
    private float phase;

    public SheenView(Context context, float cornerRadius) {
        super(context);
        this.radius = Math.max(1F, cornerRadius);
        paint.setAntiAlias(true);
        setClickable(false);
        setFocusable(false);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!com.coint.ui.client.ClientPrefs.motionFx()) return;
        if (anim == null) {
            anim = ValueAnimator.ofFloat(0F, 1F);
            anim.setDuration(9000L);
            anim.setRepeatCount(ValueAnimator.INFINITE);
            anim.setInterpolator(t -> t);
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

    public void tick(float seconds) {
        phase = (seconds % 9F) / 9F;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0F || h <= 0F) return;
        float band = Math.max(w, h) * 0.22F;
        float x = -band + phase * (w + band * 2F);
        paint.setShader(new LinearGradient(x, -h * 0.4F, x + band, h * 1.2F,
                new int[]{0x00FFFFFF, 0x0EFFFFFF, 0x00FFFFFF},
                new float[]{0F, 0.5F, 1F}, Shader.TileMode.CLAMP, null));
        paint.setStyle(Paint.Style.FILL);
        c.drawRoundRect(0F, 0F, w, h, radius, paint);
        paint.setShader(null);
    }
}
