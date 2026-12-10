package com.coint.ui.client.mui;

import icyllis.modernui.animation.ValueAnimator;
import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.graphics.RadialGradient;
import icyllis.modernui.graphics.Shader;
import icyllis.modernui.view.View;

import java.util.Locale;

/**
 * Full-panel particle layer behind the CS:GO reel. The reel cards are attached later in the
 * view tree, so the sparks/confetti stay below them no matter what the reel draws.
 */
public final class CaseFxView extends View {
    private final Paint paint = new Paint();
    private ValueAnimator anim;
    private long startedAt;
    private int tier;
    private boolean running;

    public CaseFxView(Context context) {
        super(context);
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.FILL);
        setClickable(false);
        setFocusable(false);
    }

    public void setGrade(String grade) {
        tier = 0;
        if (grade != null) {
            tier = switch (grade.toLowerCase(Locale.ROOT)) {
                case "uncommon" -> 1;
                case "rare" -> 2;
                case "epic" -> 3;
                case "legendary" -> 4;
                default -> 0;
            };
        }
        invalidate();
    }

    public void setRunning(boolean run) {
        if (run == running) return;
        running = run;
        if (run) {
            startedAt = System.nanoTime();
            if (anim == null) {
                anim = ValueAnimator.ofFloat(0F, 1F);
                anim.setDuration(1000L);
                anim.setRepeatCount(ValueAnimator.INFINITE);
                anim.addUpdateListener(a -> invalidate());
            }
            if (!anim.isRunning()) anim.start();
        } else if (anim != null) {
            anim.cancel();
        }
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (running && anim != null && !anim.isRunning()) anim.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (anim != null) anim.cancel();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas c) {
        if (!running) return;
        float w = getWidth();
        float h = getHeight();
        if (w <= 0F || h <= 0F) return;

        int save = c.save();
        c.clipRect(0F, 0F, w, h);

        float t = (System.nanoTime() - startedAt) / 1_000_000_000F;
        int primary = primary();
        int accent = accent();

        // broad glow behind the reel
        int glowAlpha = 0x12 + tier * 4;
        float radius = Math.min(w, h) * (0.55F + tier * 0.06F);
        paint.setShader(new RadialGradient(w / 2F, h / 2F, radius,
                new int[]{(glowAlpha << 24) | (primary & 0x00FFFFFF), 0x00000000},
                new float[]{0F, 1F}, Shader.TileMode.CLAMP, null));
        c.drawCircle(w / 2F, h / 2F, radius, paint);
        paint.setShader(null);

        int count = 16 + tier * 20;
        for (int i = 0; i < count; i++) {
            float speed = 0.12F + rnd(i * 17) * 0.35F;
            float life = (t * speed * (1F + tier * 0.12F) + rnd(i * 31)) % 1F;
            float px = rnd(i * 7) * w + (float) Math.sin(life * 6.283F + i * 1.7F) * 18F;
            float py = h + 12F - life * (h + 50F);
            float fade = (float) Math.sin(life * Math.PI);
            int alpha = Math.round(Math.max(0F, fade) * (90F + tier * 32F)
                    * (0.5F + 0.5F * rnd(i * 3)));
            int color = i % 5 == 0 ? accent : (i % 11 == 0 ? 0xFFFFD166 : primary);
            paint.setColor((Math.min(alpha, 235) << 24) | (color & 0x00FFFFFF));
            paint.setStrokeWidth(1.5F + tier * 0.25F);

            float size = 1.4F + rnd(i * 13) * (1.6F + tier * 0.5F);
            c.drawCircle(px, py, size, paint);

            if (tier >= 1 && i % 3 == 0) {
                c.drawLine(px, py, px + 4F, py - 9F - tier * 2F, paint);
            }
            if (tier >= 3 && i % 6 == 0) {
                int sparkle = c.save();
                c.rotate(life * 360F + i * 40F, px, py);
                c.drawRect(px - 2.5F, py - 2.5F, px + 2.5F, py + 2.5F, paint);
                c.restoreToCount(sparkle);
            }
            if (tier >= 4 && i % 9 == 0) {
                c.drawLine(px - 6F, py, px + 6F, py, paint);
                c.drawLine(px, py - 6F, px, py + 6F, paint);
            }
        }

        c.restoreToCount(save);
    }

    private int primary() {
        return switch (tier) {
            case 1 -> 0xFF2FE18A;
            case 2 -> 0xFF62D7FF;
            case 3 -> 0xFFBB63FF;
            case 4 -> 0xFFFFD166;
            default -> 0xFF7FA8D8;
        };
    }

    private int accent() {
        return switch (tier) {
            case 1 -> 0xFF62D7FF;
            case 2 -> 0xFF7A9BFF;
            case 3 -> 0xFF62D7FF;
            case 4 -> 0xFFFFA500;
            default -> 0xFF8FA4C8;
        };
    }

    private static float rnd(int seed) {
        int x = seed * 374761393 + 668265263;
        x = (x ^ (x >>> 13)) * 1274126177;
        x ^= x >>> 16;
        return (x & 0x7FFFFFFF) / (float) 0x7FFFFFFF;
    }
}
