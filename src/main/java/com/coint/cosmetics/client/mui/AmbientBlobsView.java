package com.coint.cosmetics.client.mui;

import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.graphics.RadialGradient;
import icyllis.modernui.graphics.Shader;
import icyllis.modernui.view.View;

/**
 * Slow "lava lamp" blobs of the active category accent, drawn inside the panel
 * (ported from COINT UI's {@code AmbientBlobsView}).
 *
 * <p>Runs at ~30 fps on purpose; gradients are cached per size/accent.
 * Fully disabled by the "living background" toggle ({@link UiPrefs#ambientFx()}).</p>
 */
public final class AmbientBlobsView extends View {
    private static final long FRAME_MS = 33L;
    private static final float PERIOD_MS = 24000F;

    private final Paint paint = new Paint();
    private int accent = CosmeticsDesign.ACCENT_CYAN;
    private float phase;
    private final Runnable tick = this::tick;

    private final RadialGradient[] gradients = new RadialGradient[3];
    private int cachedAccent;
    private int cachedW;
    private int cachedH;

    public AmbientBlobsView(Context context) {
        super(context);
        paint.setAntiAlias(true);
        setClickable(false);
        setFocusable(false);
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
        if (!isAttachedToWindow()) {
            return;
        }
        if (UiPrefs.ambientFx() && UiPrefs.motionFx()) {
            phase = (System.currentTimeMillis() % (long) PERIOD_MS) / PERIOD_MS
                    * (float) (Math.PI * 2D);
            invalidate();
        }
        postOnAnimationDelayed(tick, FRAME_MS);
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
    protected void onDraw(Canvas c) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0F || h <= 0F) {
            return;
        }
        if (!UiPrefs.ambientFx()) {
            return;
        }
        float p = UiPrefs.motionFx() ? phase : 0F;
        if ((int) w != cachedW || (int) h != cachedH || accent != cachedAccent) {
            rebuild(w, h);
        }

        blob(c, 0, 0.26F + 0.10F * (float) Math.sin(p), 0.34F + 0.08F * (float) Math.cos(p * 0.7D),
                w * 0.38F, 0x24);
        blob(c, 1, 0.72F + 0.09F * (float) Math.cos(p * 0.55D),
                0.62F + 0.10F * (float) Math.sin(p * 0.8D), w * 0.34F, 0x1C);
        blob(c, 2, 0.50F + 0.12F * (float) Math.sin(p * 0.4D + 2D),
                0.82F + 0.06F * (float) Math.cos(p * 0.6D), w * 0.28F, 0x16);
    }

    private void blob(Canvas c, int index, float cx, float cy, float radius, int alpha) {
        if (gradients[index] == null) {
            return;
        }
        int save = c.save();
        c.translate(cx * getWidth(), cy * getHeight());
        paint.setShader(gradients[index]);
        paint.setAlpha(alpha);
        c.drawCircle(0F, 0F, radius, paint);
        paint.setShader(null);
        paint.setAlpha(255);
        c.restoreToCount(save);
    }

    private void rebuild(float w, float h) {
        cachedW = (int) w;
        cachedH = (int) h;
        cachedAccent = accent;
        float[] radii = {w * 0.38F, w * 0.34F, w * 0.28F};
        for (int i = 0; i < 3; i++) {
            // centred at 0,0: the blob is translated on the canvas, so the cache survives motion
            gradients[i] = new RadialGradient(0F, 0F, radii[i],
                    new int[]{0xFF000000 | (accent & 0x00FFFFFF), accent & 0x00FFFFFF},
                    new float[]{0F, 1F}, Shader.TileMode.CLAMP, null);
        }
    }
}
