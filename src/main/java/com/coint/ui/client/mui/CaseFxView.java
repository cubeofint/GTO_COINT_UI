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
 *
 * <p>Normal openings use rarity-tier sparks. When the server reports a forced guarantee, the
 * layer switches to a procedural "hyperdrive" field: warm radial warp streaks, fast horizontal
 * wind streaks and yellow/red embers, all computed from closed-form time formulas (no textures).</p>
 */
public final class CaseFxView extends View {
    private final Paint paint = new Paint();
    private ValueAnimator anim;
    private long startedAt;
    private int tier;
    private boolean running;
    private boolean guaranteed;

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

    /** Switches the layer to the yellow/red guaranteed hyperdrive effect. */
    public void setGuaranteed(boolean value) {
        if (guaranteed == value) return;
        guaranteed = value;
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
        if (guaranteed) {
            drawHyperdrive(c, w, h, t);
            c.restoreToCount(save);
            return;
        }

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

    /**
     * Guaranteed hyperdrive: every particle is a closed-form function of time.
     * <ul>
     *   <li>warm core: two intersecting radial glows pulsing with sin(t);</li>
     *   <li>radial warp streaks: radius r = maxR * phase^2 (accelerating outwards), trail from r(phase - d);</li>
     *   <li>wind streaks: x = -margin + ((t * speed + seed) mod 1) * (w + 2*margin);</li>
     *   <li>embers: parabolic drift + sine wobble + motion trail;</li>
     *   <li>sparkle crosses: rotating four-point glints near the outer ring.</li>
     * </ul>
     */
    private void drawHyperdrive(Canvas c, float w, float h, float t) {
        float cx = w * 0.5F;
        float cy = h * 0.58F;
        float maxR = (float) Math.hypot(w, h) * 0.64F;
        float pulse = 0.80F + 0.20F * (float) Math.sin(t * 5.4F);
        float surge = 0.86F + 0.14F * (float) Math.sin(t * 11.7F + 1.3F);

        // --- 1. red halo + yellow/white-hot core ---
        paint.setShader(new RadialGradient(cx, cy, maxR * 1.08F,
                new int[]{withAlpha(0xFFFF3B22, 112), withAlpha(0xFFFF6A1F, 46), 0x00000000},
                new float[]{0F, 0.55F, 1F}, Shader.TileMode.CLAMP, null));
        c.drawCircle(cx, cy, maxR * 1.08F, paint);
        paint.setShader(new RadialGradient(cx, cy, maxR * 0.60F,
                new int[]{withAlpha(0xFFFFE27A, Math.round(138F * pulse)),
                        withAlpha(0xFFFFA524, Math.round(58F * surge)), 0x00000000},
                new float[]{0F, 0.55F, 1F}, Shader.TileMode.CLAMP, null));
        c.drawCircle(cx, cy, maxR * 0.60F, paint);
        paint.setShader(null);

        // warm inner ring pulse (approximated by overlapping translucent circles)
        int ringAlpha = Math.round(18F + 14F * pulse);
        paint.setColor(withAlpha(0xFFFF5A2A, ringAlpha));
        c.drawCircle(cx, cy, maxR * (0.52F + 0.05F * pulse), paint);

        // --- 2. radial warp streaks (r = maxR * phase^2) ---
        int warpCount = 118;
        for (int i = 0; i < warpCount; i++) {
            double ang = 6.283185307179586D * rnd(i * 121 + 7);
            float dirX = (float) Math.cos(ang);
            float dirY = (float) Math.sin(ang) * 0.70F;
            float speed = 0.42F + rnd(i * 19 + 3) * 0.72F;
            float phase = (t * speed + rnd(i * 43 + 11)) % 1F;
            if (phase < 0F) phase += 1F;
            float rOut = maxR * (0.06F + 0.98F * phase * phase);
            float trail = (10F + 105F * phase * phase) * (0.7F + rnd(i * 5) * 0.7F);
            float rIn = Math.max(0F, rOut - trail);
            float x0 = cx + dirX * rIn;
            float y0 = cy + dirY * rIn;
            float x1 = cx + dirX * rOut;
            float y1 = cy + dirY * rOut;
            int color = switch (i % 6) {
                case 0 -> 0xFFFFE27A;
                case 1 -> 0xFFFFD166;
                case 2 -> 0xFFFFB020;
                case 3 -> 0xFFFF7A1F;
                case 4 -> 0xFFFF4A2E;
                default -> 0xFFE22B2B;
            };
            int alpha = Math.min(235, Math.round((35F + 195F * phase)
                    * (0.45F + 0.55F * rnd(i * 23 + 5)) * surge));
            paint.setColor(withAlpha(color, alpha));
            paint.setStrokeWidth(1.0F + phase * 3.6F);
            c.drawLine(x0, y0, x1, y1, paint);
            if (phase > 0.48F) {
                float head = 1.1F + phase * 2.7F;
                c.drawCircle(x1, y1, head, paint);
            }
        }

        // --- 3. horizontal wind streaks (x = -m + phase*(w + 2m)) ---
        float margin = 180F;
        int windCount = 46;
        for (int i = 0; i < windCount; i++) {
            float speed = 0.55F + rnd(i * 31 + 17) * 1.25F;
            float phase = (t * speed + rnd(i * 13 + 2)) % 1F;
            if (phase < 0F) phase += 1F;
            boolean reverse = rnd(i * 71 + 9) < 0.34F;
            float x = reverse ? (w + margin - phase * (w + margin * 2F))
                    : (-margin + phase * (w + margin * 2F));
            float y = h * (0.06F + 0.88F * rnd(i * 53 + 4))
                    + (float) Math.sin(t * 2.2F + i * 1.7F) * 4F;
            float len = 70F + rnd(i * 29) * 250F;
            int color = i % 3 == 0 ? 0xFFFF4A2E : (i % 3 == 1 ? 0xFFFFB020 : 0xFFFFE27A);
            int alpha = Math.min(200, Math.round(60F + 125F * (0.35F + 0.65F * phase) * surge));
            paint.setColor(withAlpha(color, alpha));
            paint.setStrokeWidth(1.0F + rnd(i * 11) * 2.2F);
            if (reverse) c.drawLine(x, y, x + len, y, paint);
            else c.drawLine(x, y, x - len, y, paint);
        }

        // --- 4. rising embers with trails and wobble ---
        int emberCount = 92;
        for (int i = 0; i < emberCount; i++) {
            float speed = 0.34F + rnd(i * 37 + 19) * 0.64F;
            float phase = (t * speed + rnd(i * 17 + 3)) % 1F;
            if (phase < 0F) phase += 1F;
            float baseX = rnd(i * 61 + 1) * w;
            float wobble = (float) Math.sin(phase * 9.0F + i * 1.9F) * (10F + 18F * rnd(i * 7));
            float x = baseX + wobble + (phase - 0.5F) * w * 0.10F;
            float y = h + 14F - phase * (h + 58F);
            float prev = Math.max(0F, phase - (0.018F + 0.022F * speed));
            float prevWobble = (float) Math.sin(prev * 9.0F + i * 1.9F) * (10F + 18F * rnd(i * 7));
            float px = baseX + prevWobble + (prev - 0.5F) * w * 0.10F;
            float py = h + 14F - prev * (h + 58F);
            float fade = (float) Math.sin(Math.min(1F, phase) * Math.PI);
            int color = switch (i % 5) {
                case 0 -> 0xFFFFE27A;
                case 1 -> 0xFFFFD166;
                case 2 -> 0xFFFF9E2A;
                case 3 -> 0xFFFF5A2E;
                default -> 0xFFFF2E3A;
            };
            int alpha = Math.min(235, Math.round(fade * (95F + 135F * rnd(i * 3 + 1)) * surge));
            paint.setColor(withAlpha(color, alpha));
            paint.setStrokeWidth(0.9F + rnd(i * 23) * 2.2F);
            c.drawLine(px, py, x, y, paint);
            float size = 1.2F + rnd(i * 41 + 13) * 2.8F;
            c.drawCircle(x, y, size, paint);
        }

        // --- 5. rotating sparkle crosses on the outer orbit ---
        int sparkleCount = 18;
        for (int i = 0; i < sparkleCount; i++) {
            double ang = 6.283185307179586D * rnd(i * 83 + 17);
            float phase = (t * (0.35F + rnd(i * 11) * 0.35F) + rnd(i * 47 + 8)) % 1F;
            float radius = maxR * (0.20F + 0.72F * phase);
            float x = cx + (float) Math.cos(ang) * radius;
            float y = cy + (float) Math.sin(ang) * radius * 0.72F;
            if (x < -20F || x > w + 20F || y < -20F || y > h + 20F) continue;
            int alpha = Math.round((float) Math.sin(phase * Math.PI) * 190F * surge);
            if (alpha <= 4) continue;
            paint.setColor(withAlpha(i % 2 == 0 ? 0xFFFFE27A : 0xFFFF6A2E, alpha));
            paint.setStrokeWidth(1.6F);
            int save = c.save();
            c.rotate((float) Math.toDegrees(t * 1.7F + i * 1.3F), x, y);
            float arm = 4.5F + 4.5F * rnd(i * 7 + 2);
            c.drawLine(x - arm, y, x + arm, y, paint);
            c.drawLine(x, y - arm, x, y + arm, paint);
            c.drawCircle(x, y, 1.8F, paint);
            c.restoreToCount(save);
        }
    }

    private static int withAlpha(int color, int alpha) {
        int a = Math.max(0, Math.min(255, alpha));
        return (a << 24) | (color & 0x00FFFFFF);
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
