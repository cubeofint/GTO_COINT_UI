package com.coint.ui.client.menu;

import icyllis.modernui.animation.ValueAnimator;
import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.graphics.RadialGradient;
import icyllis.modernui.graphics.Shader;
import icyllis.modernui.view.View;

/**
 * The atom around the big COINT GTO mark: two thin luminous orbits and electrons with trails.
 *
 * <p>Lines are drawn as short canvas segments so they stay perfectly smooth at any resolution
 * (the splash cannot use Canvas, which is why it uses the dense-dot variant instead).</p>
 */
public final class OrbitView extends View {
    private final Paint line = new Paint();
    private final Paint dot = new Paint();
    private ValueAnimator anim;
    private RadialGradient halo;
    private float haloSize;
    private float phase;

    public OrbitView(Context context) {
        super(context);
        line.setAntiAlias(true);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(1.4F);
        dot.setAntiAlias(true);
        setClickable(false);
        setFocusable(false);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!com.coint.ui.client.ClientPrefs.motionFx()) return;
        if (anim == null) {
            anim = ValueAnimator.ofFloat(0F, 1F);
            anim.setDuration(12000L);
            anim.setRepeatCount(ValueAnimator.INFINITE);
            anim.setInterpolator(t -> t);
            anim.addUpdateListener(a -> {
                phase = System.currentTimeMillis() / 1000F;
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

    public void tick(float seconds) {
        phase = seconds;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0F || h <= 0F) return;
        float size = Math.min(w, h);
        float cx = w / 2F;
        float cy = h / 2F;
        boolean motion = com.coint.ui.client.ClientPrefs.motionFx();
        float t = motion ? phase : 0F;

        if (halo == null || Math.abs(haloSize - size) > 0.5F) {
            haloSize = size;
            halo = new RadialGradient(cx, cy, size * 0.48F,
                    new int[]{0x552C5BFF, 0x002C5BFF}, new float[]{0F, 1F},
                    Shader.TileMode.CLAMP, null);
        }
        float breathe = 0.5F + 0.5F * (float) Math.sin(t * 1.1D);
        float save = c.save();
        line.setShader(halo);
        line.setStyle(Paint.Style.FILL);
        line.setAlpha(Math.round(45F + 30F * breathe));
        c.drawCircle(cx, cy, size * 0.48F, line);
        line.setShader(null);
        line.setAlpha(255);
        line.setStyle(Paint.Style.STROKE);
        c.restoreToCount((int) save);

        float rx = size * 0.46F;
        float ry = size * 0.145F;
        for (int ring = 0; ring < 2; ring++) {
            double rot = t * (0.20D + ring * 0.05D) + ring * Math.PI / 2.4D;
            float cos = (float) Math.cos(rot);
            float sin = (float) Math.sin(rot);
            line.setColor(ring == 0 ? 0x554169F5 : 0x4462D7FF);
            float px = 0F;
            float py = 0F;
            int steps = 180;
            for (int i = 0; i <= steps; i++) {
                double a = i * Math.PI * 2D / steps;
                float ex = (float) Math.cos(a) * rx;
                float ey = (float) Math.sin(a) * ry;
                float x = cx + ex * cos - ey * sin;
                float y = cy + ex * sin + ey * cos;
                if (i > 0) c.drawLine(px, py, x, y, line);
                px = x;
                py = y;
            }

            double ea = t * (1.7D + ring * 0.8D) + ring * 2.2D;
            for (int trail = 3; trail >= 0; trail--) {
                double aa = ea - trail * 0.07D;
                float ex = (float) Math.cos(aa) * rx;
                float ey = (float) Math.sin(aa) * ry;
                float x = cx + ex * cos - ey * sin;
                float y = cy + ex * sin + ey * cos;
                dot.setColor(trail == 0 ? 0xFFEAF7FF : 0xFF62D7FF);
                dot.setAlpha(trail == 0 ? 255 : Math.max(0, 120 - trail * 35));
                float d = trail == 0 ? 5.5F : 3.5F;
                c.drawCircle(x, y, d, dot);
            }
        }
        dot.setAlpha(255);
    }
}
