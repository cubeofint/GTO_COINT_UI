package com.coint.cosmetics.client.mui;

import icyllis.modernui.animation.ValueAnimator;
import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.graphics.RadialGradient;
import icyllis.modernui.graphics.Shader;
import icyllis.modernui.view.View;

/**
 * "Ink bloom" that runs when another category is opened: a soft radial wash in the new tab's
 * accent colour expands from the pressed button across the whole panel and fades out
 * (ported from COINT UI's {@code TabWaveView}).
 *
 * <p>Drawn inside the panel silhouette (rounded-rect clip). Purely decorative: obeys
 * {@link UiPrefs#motionFx()}.</p>
 */
public final class TabWaveView extends View {
    private static final long DURATION_MS = 620L;
    /** Peak alpha of the wash, on the 0..255 scale. */
    private static final int PEAK_ALPHA = 34;

    private final Paint paint = new Paint();
    private final int[] colors = new int[3];
    private final float[] stops = {0F, 0.55F, 1F};

    private int accent = CosmeticsDesign.ACCENT_CYAN;
    private float radius = 32F;
    private float cx;
    private float cy;
    private float progress = 1F;   // 1 = finished, nothing to draw
    private ValueAnimator anim;

    public TabWaveView(Context context) {
        super(context);
        paint.setAntiAlias(true);
        setClickable(false);
        setFocusable(false);
    }

    /** Must match the panel corner radius so the wash never shows square corners. */
    public void setCornerRadius(float radius) {
        this.radius = Math.max(0F, radius);
    }

    /** Starts the bloom from {@code (x, y)} in this view's coordinates. */
    public void start(float x, float y, int color) {
        if (!UiPrefs.motionFx()) {
            progress = 1F;
            return;
        }
        accent = color & 0x00FFFFFF;
        cx = x;
        cy = y;
        progress = 0F;
        invalidate();
        if (anim != null) {
            anim.cancel();
        }
        anim = ValueAnimator.ofFloat(0F, 1F);
        anim.setDuration(DURATION_MS);
        anim.addUpdateListener(a -> {
            progress = (float) a.getAnimatedValue();
            invalidate();
        });
        anim.start();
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
    protected void onDetachedFromWindow() {
        if (anim != null) {
            anim.cancel();
            anim = null;
        }
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas c) {
        if (progress >= 1F) {
            return;
        }
        float w = getWidth();
        float h = getHeight();
        if (w <= 0F || h <= 0F) {
            return;
        }

        float p = Math.min(1F, progress);
        // the ring rushes out first, then the whole wash dies down
        float reach = 1F - (1F - p) * (1F - p);
        float maxR = (float) Math.hypot(Math.max(cx, w - cx), Math.max(cy, h - cy));
        float r = Math.max(1F, maxR * reach);
        float fade = (1F - p) * (1F - p);
        int a = Math.round(PEAK_ALPHA * fade);
        if (a <= 0) {
            return;
        }

        colors[0] = (a << 24) | accent;
        colors[1] = (Math.round(a * 0.45F) << 24) | accent;
        colors[2] = accent & 0x00FFFFFF;
        paint.setShader(new RadialGradient(cx, cy, r, colors, stops,
                Shader.TileMode.CLAMP, null));
        c.drawRoundRect(0F, 0F, w, h, radius, paint);
        paint.setShader(null);
    }
}
