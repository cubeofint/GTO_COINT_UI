package com.coint.ui.client.menu;

import icyllis.modernui.animation.ValueAnimator;
import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.LinearGradient;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.graphics.RadialGradient;
import icyllis.modernui.graphics.Shader;
import icyllis.modernui.view.View;

/**
 * Living background of the title screen: navy gradient, two breathing glows, a drifting grid,
 * dust motes and one slow diagonal light sweep. All of it is drawn with two gradients and a
 * handful of rects, so the menu idles at ~30 fps without touching the GPU much.
 */
public final class TitleBackdropView extends View {
    private final Paint paint = new Paint();
    private final Paint line = new Paint();
    private final Paint dot = new Paint();
    private ValueAnimator anim;

    private LinearGradient bg;
    private LinearGradient topShade;
    private LinearGradient bottomShade;
    private RadialGradient blueGlow;
    private RadialGradient cyanGlow;
    private RadialGradient violetGlow;
    private int cachedW;
    private int cachedH;
    private float phase;

    public TitleBackdropView(Context context) {
        super(context);
        paint.setAntiAlias(true);
        line.setAntiAlias(false);
        line.setStrokeWidth(1F);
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
            anim.setDuration(16000L);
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

    /** Driven by the fragment's single animator; reliable even if onAttached is not called. */
    public void tick(float seconds) {
        phase = seconds;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0F || h <= 0F) return;
        if ((int) w != cachedW || (int) h != cachedH) rebuild(w, h);

        boolean motion = com.coint.ui.client.ClientPrefs.motionFx();
        float t = motion ? phase : 0F;

        paint.setStyle(Paint.Style.FILL);
        paint.setShader(bg);
        c.drawRect(0F, 0F, w, h, paint);

        // breathing nebula glows, drawn as vector gradients (no raster backdrop)
        glow(c, blueGlow, w * (0.15F + 0.02F * (float) Math.sin(t * 0.20D)),
                h * (0.24F + 0.02F * (float) Math.cos(t * 0.16D)), 0.24F);
        glow(c, cyanGlow, w * (0.86F + 0.02F * (float) Math.cos(t * 0.17D)),
                h * (0.78F + 0.02F * (float) Math.sin(t * 0.19D)), 0.18F);
        glow(c, violetGlow, w * (0.64F + 0.03F * (float) Math.sin(t * 0.11D)),
                h * (0.34F + 0.02F * (float) Math.cos(t * 0.14D)), 0.14F);

        // drifting blueprint grid: the visual from the build you liked, now animated
        float step = Math.max(52F, Math.min(w, h) * 0.062F);
        float off = (t * 7F) % step;
        line.setStrokeWidth(1F);
        line.setColor(0x0AFFFFFF);
        for (float x = -step + off; x < w + step; x += step) {
            c.drawLine(x, 0F, x, h, line);
        }
        for (float y = -step + off * 0.6F; y < h + step; y += step) {
            c.drawLine(0F, y, w, y, line);
        }

        // slow aurora band
        int save = c.save();
        c.rotate(-14F, w / 2F, h / 2F);
        float band = w * 0.22F;
        float pos = ((t * 0.02F) % 1.3F) * (w * 1.4F) - w * 0.2F;
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(pos - band, 0F, pos + band, 0F,
                new int[]{0x00000000, 0x0A7FD8FF, 0x00000000},
                new float[]{0F, 0.5F, 1F}, Shader.TileMode.CLAMP, null));
        c.drawRect(pos - band, -h, pos + band, h * 2F, paint);
        paint.setShader(null);
        c.restoreToCount(save);

        paint.setStyle(Paint.Style.FILL);
        paint.setShader(topShade);
        c.drawRect(0F, 0F, w, h * 0.20F, paint);
        paint.setShader(bottomShade);
        c.drawRect(0F, h * 0.78F, w, h, paint);
        paint.setShader(null);
    }

    /* ------------------------------------------------------------ particles */

    /** Photons: fast bright streaks crossing the screen with a fading tail. */
    private void photons(Canvas c, float w, float h, float t) {
        line.setStrokeWidth(1.5F);
        for (int i = 0; i < 12; i++) {
            float dir = (i % 2 == 0) ? 1F : -1F;
            float speed = 55F + (i % 4) * 18F;
            float raw = hash(i, 5) * (w + 200F) + t * speed * dir;
            float x = ((raw % (w + 200F)) + (w + 200F)) % (w + 200F) - 100F;
            float y = hash(i, 6) * h + (float) Math.sin(t * 0.45D + i) * 24F;
            float vy = ((i % 3) - 1) * 0.3F;
            for (int trail = 0; trail < 4; trail++) {
                float a = (1F - trail / 4F) * 0.38F;
                line.setColor(withAlpha(i % 3 == 0 ? 0xFF8FE8FF : 0xFFEAF0FF, a));
                c.drawLine(x - dir * trail * 5F, y - vy * trail * 5F,
                        x - dir * (trail + 1) * 5F, y - vy * (trail + 1) * 5F, line);
            }
        }
    }

    /** Quarks: slow drifting glowing points with short trails. */
    private void quarks(Canvas c, float w, float h, float t) {
        for (int i = 0; i < 26; i++) {
            float x = hash(i, 7) * w + (float) Math.sin(t * 0.30D + i) * 40F;
            float y = hash(i, 8) * h + (float) Math.cos(t * 0.24D + i * 0.7D) * 30F;
            for (int trail = 2; trail >= 0; trail--) {
                float tx = x - (float) Math.cos(t * 0.4D + i) * trail * 5F;
                float ty = y - (float) Math.sin(t * 0.4D + i) * trail * 5F;
                dot.setColor(withAlpha(trail == 0 ? 0xFFEAF7FF : (i % 4 == 0 ? 0xFF62D7FF : 0xFF8FB4FF),
                        trail == 0 ? 0.85F : 0.25F - trail * 0.07F));
                float d = trail == 0 ? 3F : 2F;
                c.drawRect(tx - d / 2F, ty - d / 2F, tx + d / 2F, ty + d / 2F, dot);
            }
        }
    }

    /* ------------------------------------------------------------ astronomy */

    private void stars(Canvas c, float w, float h, float t) {
        for (int i = 0; i < 150; i++) {
            float px = (hash(i, 1) * w + t * (1.2F + (i % 4) * 0.4F)) % w;
            float py = hash(i, 2) * h + (float) Math.sin(t * 0.15D + i) * 3F;
            float twinkle = 0.15F + 0.85F * (0.5F + 0.5F * (float) Math.sin(t * (0.5D + (i % 6) * 0.11D) + i * 1.7D));
            int size = i % 13 == 0 ? 2 : 1;
            dot.setColor(withAlpha(i % 5 == 0 ? 0xFF9EC5FF : 0xFFEAF0FF, 0.55F * twinkle));
            c.drawRect(px, py, px + size, py + size, dot);
        }
    }

    /** Two faint atom systems and their electrons: the physics counterpart to the title art. */
    private void atoms(Canvas c, float w, float h, float t) {
        line.setStrokeWidth(1F);
        atom(c, w * 0.15F, h * 0.76F, w * 0.20F, h * 0.070F, t * 0.14D, 1F, t);
        atom(c, w * 0.88F, h * 0.22F, w * 0.15F, h * 0.052F, -t * 0.11D + 1D, 0.8F, t);
        atom(c, w * 0.52F, h * 0.52F, w * 0.31F, h * 0.105F, t * 0.06D + 2D, 0.55F, t);
    }

    private void atom(Canvas c, float cx, float cy, float rx, float ry, double baseRot,
                      float strength, float t) {
        for (int ring = 0; ring < 2; ring++) {
            double rot = baseRot + ring * Math.PI / 3D;
            float cos = (float) Math.cos(rot);
            float sin = (float) Math.sin(rot);
            int color = ring == 0 ? 0x664169F5 : 0x4462D7FF;
            line.setColor(withAlpha(color, 0.55F * strength));
            int steps = 72;
            float prevX = 0F;
            float prevY = 0F;
            for (int i = 0; i <= steps; i++) {
                double a = i * Math.PI * 2D / steps;
                float ex = (float) Math.cos(a) * rx;
                float ey = (float) Math.sin(a) * ry;
                float px = cx + ex * cos - ey * sin;
                float py = cy + ex * sin + ey * cos;
                if (i > 0) c.drawLine(prevX, prevY, px, py, line);
                prevX = px;
                prevY = py;
            }

            // electrons with a short trail
            double a = t * (0.8D + ring * 0.5D) + ring * 2D;
            for (int trail = 3; trail >= 0; trail--) {
                double aa = a - trail * 0.06D;
                float ex = (float) Math.cos(aa) * rx;
                float ey = (float) Math.sin(aa) * ry;
                float px = cx + ex * cos - ey * sin;
                float py = cy + ex * sin + ey * cos;
                dot.setColor(withAlpha(trail == 0 ? 0xFFEAF7FF : 0xFF62D7FF,
                        strength * (trail == 0 ? 0.75F : 0.22F - trail * 0.05F)));
                float d = trail == 0 ? 2.2F : 1.4F;
                c.drawRect(px - d / 2F, py - d / 2F, px + d / 2F, py + d / 2F, dot);
            }
        }
    }

    private void shootingStar(Canvas c, float w, float h, float t) {
        float period = 7F;
        float phase = (t % period) / period;
        if (phase > 0.09F) return;
        float p = phase / 0.09F;
        float sx = w * (0.55F + 0.35F * p);
        float sy = h * (0.06F + 0.28F * p);
        float dx = -90F;
        float dy = 46F;
        line.setStrokeWidth(1.6F);
        for (int i = 0; i < 9; i++) {
            float k = i / 8F;
            float x0 = sx + dx * k;
            float y0 = sy + dy * k;
            float x1 = x0 + dx * 0.12F;
            float y1 = y0 + dy * 0.12F;
            line.setColor(withAlpha(0xFFEAF7FF, (1F - k) * 0.55F));
            c.drawLine(x0, y0, x1, y1, line);
        }
    }

    private static float hash(int i, int salt) {
        double v = Math.sin(i * 12.9898D + salt * 78.233D) * 43758.5453D;
        return (float) (v - Math.floor(v));
    }

    private static int withAlpha(int rgb, float alpha) {
        int a = Math.max(0, Math.min(255, Math.round(alpha * 255F)));
        return (a << 24) | (rgb & 0x00FFFFFF);
    }

    private void glow(Canvas c, RadialGradient gradient, float cx, float cy, float alpha) {
        if (gradient == null) return;
        int save = c.save();
        c.translate(cx, cy);
        paint.setShader(gradient);
        paint.setAlpha(Math.round(alpha * 255F));
        c.drawCircle(0F, 0F, Math.max(getWidth(), getHeight()) * 0.45F, paint);
        paint.setShader(null);
        paint.setAlpha(255);
        c.restoreToCount(save);
    }

    private void sweep(Canvas c, float w, float h, float t) {
        int save = c.save();
        c.rotate(-16F, w / 2F, h / 2F);
        float band = w * 0.16F;
        float travel = (t * 42F) % (w * 1.8F) - w * 0.4F;
        paint.setShader(new LinearGradient(travel - band, 0F, travel + band, 0F,
                new int[]{0x00FFFFFF, 0x12EAF7FF, 0x00FFFFFF},
                new float[]{0F, 0.5F, 1F}, Shader.TileMode.CLAMP, null));
        c.drawRect(travel - band, -h, travel + band, h * 2F, paint);
        paint.setShader(null);
        c.restoreToCount(save);
    }

    private void rebuild(float w, float h) {
        cachedW = (int) w;
        cachedH = (int) h;
        bg = new LinearGradient(0F, 0F, 0F, h,
                new int[]{0xFF03060C, 0xFF081020, 0xFF050A14},
                new float[]{0F, 0.55F, 1F}, Shader.TileMode.CLAMP, null);
        topShade = new LinearGradient(0F, 0F, 0F, h * 0.22F,
                new int[]{0xC003060C, 0x0003060C},
                new float[]{0F, 1F}, Shader.TileMode.CLAMP, null);
        bottomShade = new LinearGradient(0F, h * 0.72F, 0F, h,
                new int[]{0x0003060C, 0xD004080F},
                new float[]{0F, 1F}, Shader.TileMode.CLAMP, null);

        float radius = Math.max(w, h) * 0.46F;
        blueGlow = new RadialGradient(0F, 0F, radius,
                new int[]{0xFF2C5BFF, 0x002C5BFF}, new float[]{0F, 1F},
                Shader.TileMode.CLAMP, null);
        cyanGlow = new RadialGradient(0F, 0F, radius * 0.86F,
                new int[]{0xFF38C4FF, 0x0038C4FF}, new float[]{0F, 1F},
                Shader.TileMode.CLAMP, null);
        violetGlow = new RadialGradient(0F, 0F, radius * 0.80F,
                new int[]{0xFF7A4DFF, 0x007A4DFF}, new float[]{0F, 1F},
                Shader.TileMode.CLAMP, null);
    }
}
