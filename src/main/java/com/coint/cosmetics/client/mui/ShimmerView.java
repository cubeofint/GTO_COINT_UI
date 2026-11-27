package com.coint.cosmetics.client.mui;

import icyllis.modernui.animation.ValueAnimator;
import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.LinearGradient;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.graphics.Shader;
import icyllis.modernui.view.View;

/**
 * Rounded button background with a slow moving highlight, ported from COINT UI
 * ({@code com.coint.ui.client.mui.ShimmerView}).
 * <p>
 * The gradient and the moving band both run along a true 45 degree vector (1:1), never
 * corner-to-corner: {@code GradientDrawable.Orientation.TL_BR} stretches to the aspect ratio,
 * which looks wrong on wide buttons.</p>
 */
public final class ShimmerView extends View {
    private final Paint paint = new Paint();
    private final int[] colors;
    private final int highlight;
    private final float radius;
    private ValueAnimator anim;
    private float phase;

    /** Default blue CTA, radius = height / 2. */
    public ShimmerView(Context context) {
        this(context, CosmeticsDesign.SHIMMER_BLUE, CosmeticsDesign.SHIMMER_BLUE_HIGHLIGHT, -1F);
    }

    /** Gold (premium) CTA, radius = height / 2. */
    public static ShimmerView gold(Context context, float radius) {
        return new ShimmerView(context, CosmeticsDesign.SHIMMER_GOLD,
                CosmeticsDesign.SHIMMER_GOLD_HIGHLIGHT, radius);
    }

    public ShimmerView(Context context, int[] colors, int highlight, float radius) {
        super(context);
        this.colors = colors;
        this.highlight = highlight;
        this.radius = radius;
        paint.setAntiAlias(true);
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

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0F || h <= 0F) {
            return;
        }
        float r = radius > 0F ? Math.min(radius, h / 2F) : h / 2F;

        paint.setStyle(Paint.Style.FILL);
        // true 45 degrees (1:1 direction), independent of the button aspect ratio
        float len = w + h;
        float cx = w / 2F;
        float cy = h / 2F;
        paint.setShader(new LinearGradient(cx - len / 2F, cy - len / 2F,
                cx + len / 2F, cy + len / 2F,
                colors, null, Shader.TileMode.CLAMP, null));
        c.drawRoundRect(0F, 0F, w, h, r, paint);

        // moving pale band, also along the 45 degree diagonal
        float band = Math.min(w, h) * 0.55F;
        float x = -band + phase * (w + h + band * 2F);
        paint.setShader(new LinearGradient(x, x, x + band, x + band,
                new int[]{highlight & 0x00FFFFFF, highlight, highlight & 0x00FFFFFF},
                new float[]{0F, 0.5F, 1F}, Shader.TileMode.CLAMP, null));
        c.drawRoundRect(0F, 0F, w, h, r, paint);
        paint.setShader(null);
    }
}
