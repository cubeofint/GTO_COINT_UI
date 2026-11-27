package com.coint.ui.client.mui;

import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.LinearGradient;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.graphics.Shader;
import icyllis.modernui.view.View;

/** Soft accent wash at the top of the panel; its tint follows the active tab. */
public final class TabAccentView extends View {
    private final Paint paint = new Paint();
    private int accent = 0xFF62D7FF;
    private float radius = 32F;
    private float alpha = 1F;
    private icyllis.modernui.animation.ValueAnimator fadeAnim;

    public TabAccentView(Context context) {
        super(context);
        paint.setAntiAlias(true);
        setClickable(false);
        setFocusable(false);
    }

    /** Must match the panel corner radius so the wash never shows square corners. */
    public void setCornerRadius(float radius) {
        this.radius = Math.max(0F, radius);
        invalidate();
    }

    /** Cross-fades to the accent of the newly opened tab. */
    public void setAccent(int color) {
        this.accent = color;
        if (!com.coint.ui.client.ClientPrefs.motionFx()) {
            alpha = 1F;
            invalidate();
            return;
        }
        if (fadeAnim != null) fadeAnim.cancel();
        fadeAnim = MuiAnim.spring(
                icyllis.modernui.animation.ValueAnimator.ofFloat(0F, 1F));
        fadeAnim.setDuration(420L);
        fadeAnim.addUpdateListener(a -> {
            alpha = (float) a.getAnimatedValue();
            invalidate();
        });
        fadeAnim.start();
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0F || h <= 0F) return;
        if (alpha <= 0.01F) return;

        int top = ((int) (0x18 * alpha) << 24) | (accent & 0x00FFFFFF);
        paint.setShader(new LinearGradient(0F, 0F, 0F, h,
                new int[]{top, accent & 0x00FFFFFF}, new float[]{0F, 1F},
                Shader.TileMode.CLAMP, null));
        c.drawRoundRect(0F, 0F, w, h, radius, paint);
        paint.setShader(null);
    }
}
