package com.coint.ui.client.mui;

import icyllis.modernui.animation.ValueAnimator;
import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.LinearGradient;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.graphics.Shader;
import icyllis.modernui.view.View;

/** Rounded blue button background with a slow moving gradient highlight. */
public final class ShimmerView extends View {
    private static final int[] BLUE = {0xFF2168FF, 0xFF0B47A8, 0xFF175CFF, 0xFF0A3A8F};

    private final Paint paint = new Paint();
    private final int[] colors;
    private final int highlight;
    private final float radius;
    private ValueAnimator anim;
    private float phase;
    private float uiOpacity = 1F;
    private LinearGradient baseGradient;
    private float baseW = -1F;
    private float baseH = -1F;
    private float baseR = -1F;

    public ShimmerView(Context context) {
        this(context, BLUE, 0x55FFFFFF, -1F);
    }

    public ShimmerView(Context context, int[] colors, int highlight) {
        this(context, colors, highlight, -1F);
    }

    public ShimmerView(Context context, int[] colors, int highlight, float radius) {
        super(context);
        this.colors = colors;
        this.highlight = highlight;
        this.radius = radius;
        paint.setAntiAlias(true);
    }

    public void setUiOpacity(float opacity) {
        uiOpacity = Math.max(0F, Math.min(1F, opacity));
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (anim == null) {
            anim = ValueAnimator.ofFloat(0F, 1F);
            anim.setDuration(2600L);
            anim.setRepeatCount(ValueAnimator.INFINITE);
            anim.addUpdateListener(a -> {
                phase = (float) a.getAnimatedValue();
                if (isShown()) invalidate();
            });
        }
        if (!anim.isRunning()) anim.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (anim != null) anim.cancel();
        super.onDetachedFromWindow();
    }

    private LinearGradient baseGradient(float w, float h, float r, float len,
                                        float cx, float cy) {
        if (baseGradient == null || w != baseW || h != baseH || r != baseR) {
            baseW = w;
            baseH = h;
            baseR = r;
            baseGradient = new LinearGradient(cx - len / 2F, cy - len / 2F,
                    cx + len / 2F, cy + len / 2F,
                    colors, null, Shader.TileMode.CLAMP, null);
        }
        return baseGradient;
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0F || h <= 0F) return;
        float r = radius > 0F ? Math.min(radius, h / 2F) : h / 2F;

        int alpha = Math.round(255F * uiOpacity);
        paint.setStyle(Paint.Style.FILL);
        // true 45° (1:1 direction), independent of the button aspect ratio
        float len = w + h;
        float cx = w / 2F;
        float cy = h / 2F;
        paint.setShader(baseGradient(w, h, r, len, cx, cy));
        paint.setAlpha(alpha);
        c.drawRoundRect(0F, 0F, w, h, r, paint);

        // moving pale band, also along the 45° diagonal
        float band = Math.min(w, h) * 0.55F;
        float x = -band + phase * (w + h + band * 2F);
        paint.setShader(new LinearGradient(x, x, x + band, x + band,
                new int[]{highlight & 0x00FFFFFF, highlight, highlight & 0x00FFFFFF},
                new float[]{0F, 0.5F, 1F}, Shader.TileMode.CLAMP, null));
        paint.setAlpha(alpha);
        c.drawRoundRect(0F, 0F, w, h, r, paint);
        paint.setShader(null);
        paint.setAlpha(255);
    }
}
