package com.coint.ui.client.menu;

import icyllis.modernui.animation.ValueAnimator;
import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.graphics.RadialGradient;
import icyllis.modernui.graphics.Shader;
import icyllis.modernui.view.View;

/**
 * The COINT atom mark, drawn as vectors (not a texture) so it stays razor sharp at any size.
 *
 * <p>It is the real logo geometry: a white rounded tile, a dark ellipse and a blue ellipse tilted
 * in opposite directions, plus the dark core. The two rings sway a couple of degrees and the halo
 * breathes, which gives the title screen a living brand element without a per-frame shader.</p>
 */
public final class TitleMarkView extends View {
    private final Paint fill = new Paint();
    private final Paint stroke = new Paint();
    private ValueAnimator anim;
    private RadialGradient halo;
    private float phase;
    private float haloRadius;

    public TitleMarkView(Context context) {
        super(context);
        fill.setAntiAlias(true);
        stroke.setAntiAlias(true);
        stroke.setStyle(Paint.Style.STROKE);
        setClickable(false);
        setFocusable(false);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!com.coint.ui.client.ClientPrefs.motionFx()) return;
        if (anim == null) {
            anim = ValueAnimator.ofFloat(0F, 1F);
            anim.setDuration(14000L);
            anim.setRepeatCount(ValueAnimator.INFINITE);
            anim.setInterpolator(t -> t);
            anim.addUpdateListener(a -> {
                phase = System.currentTimeMillis() / 1000F;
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
        phase = seconds;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0F || h <= 0F) return;
        float size = Math.min(w, h);
        float k = size / 100F;
        float breathe = com.coint.ui.client.ClientPrefs.motionFx()
                ? 0.5F + 0.5F * (float) Math.sin(phase * 1.2D)
                : 0.5F;

        c.save();
        c.translate((w - size) / 2F, (h - size) / 2F);

        if (halo == null || Math.abs(haloRadius - size) > 0.5F) {
            haloRadius = size;
            halo = new RadialGradient(50F * k, 50F * k, size * 0.78F,
                    new int[]{0x662C5BFF, 0x002C5BFF}, new float[]{0F, 1F},
                    Shader.TileMode.CLAMP, null);
        }
        fill.setStyle(Paint.Style.FILL);
        fill.setShader(halo);
        fill.setAlpha(Math.round(90F + 50F * breathe));
        c.drawCircle(50F * k, 50F * k, size * 0.78F, fill);
        fill.setShader(null);
        fill.setAlpha(255);

        c.scale(k, k);

        fill.setColor(0xFFEAF0FF);
        c.drawRoundRect(0F, 0F, 100F, 100F, 24F, fill);

        float sway = com.coint.ui.client.ClientPrefs.motionFx()
                ? 7F * (float) Math.sin(phase * 0.9D)
                : 0F;

        // dark ring behind, blue ring in front: the same layering as the logo file
        stroke.setStrokeWidth(6.2F);
        stroke.setColor(0xFF16233C);
        c.save();
        c.rotate(-48F - sway, 50F, 50F);
        c.scale(1F, 0.42F, 50F, 50F);
        c.drawCircle(50F, 50F, 36F, stroke);
        c.restore();

        stroke.setColor(0xFF3E63E8);
        c.save();
        c.rotate(48F + sway, 50F, 50F);
        c.scale(1F, 0.42F, 50F, 50F);
        c.drawCircle(50F, 50F, 36F, stroke);
        c.restore();

        fill.setColor(0xFF101A2C);
        c.drawRoundRect(39.5F, 39.5F, 60.5F, 60.5F, 4.5F, fill);

        c.restore();
    }
}
