package com.coint.ui.client.mui;

import icyllis.modernui.animation.AnimatorListener;
import icyllis.modernui.animation.Animator;
import icyllis.modernui.animation.ValueAnimator;
import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.graphics.RadialGradient;
import icyllis.modernui.graphics.Shader;
import icyllis.modernui.graphics.drawable.ImageDrawable;
import icyllis.modernui.text.StaticLayout;
import icyllis.modernui.text.TextPaint;
import icyllis.modernui.view.View;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Locale;

/**
 * Custom-drawn CS:GO reel. Everything (cards, icons, offset) is painted in {@link #onDraw},
 * so animating the offset cannot be lost to child-layout/repaint quirks.
 */
public final class CaseReelView extends View {
    private static final float CELL_W = 100F;
    private static final float CELL_H = 140F;
    private static final float GAP = 10F;
    private static final float STEP = CELL_W + GAP;

    private final Paint fill = new Paint();
    private final Paint stroke = new Paint();
    private final Paint particlePaint = new Paint();
    private final TextPaint textPaint = new TextPaint();

    private List<ItemStack> reel = List.of();
    private int resultIndex = 40;
    private float offset;
    private float progress;
    private int lastTick = -1;
    private int tier;
    private boolean running;
    private ValueAnimator anim;

    public CaseReelView(Context context) {
        super(context);
        fill.setAntiAlias(true);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(0xFF0A1A33);
        stroke.setAntiAlias(true);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(1F);
        stroke.setColor(0xFF1B3466);
        particlePaint.setAntiAlias(true);
        particlePaint.setStyle(Paint.Style.FILL);
        textPaint.setAntiAlias(true);
        textPaint.setTypeface(MuiUi.alumniBold());
        textPaint.setTextSize(12F);
        textPaint.setColor(0xFFFFD166);
        setClickable(false);
        setFocusable(false);
    }

    public void setReel(List<ItemStack> stacks, int index) {
        reel = stacks == null ? List.of() : List.copyOf(stacks);
        resultIndex = Math.max(0, Math.min(index, Math.max(0, reel.size() - 1)));
        offset = 0F;
        for (ItemStack stack : reel) ItemIcons.warm(stack);
        invalidate();
    }

    /** Case grade drives the particle palette, count and intensity. */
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
    }

    public boolean isEmpty() {
        return reel.isEmpty();
    }

    public void start(long duration, Runnable done, java.util.function.IntConsumer tick) {
        stop();
        if (reel.isEmpty()) {
            if (done != null) done.run();
            return;
        }
        lastTick = -1;
        progress = 0F;
        running = true;
        final float target = getWidth() / 2F - (resultIndex * STEP + CELL_W / 2F);
        offset = 0F;
        invalidate();
        ValueAnimator valueAnimator = ValueAnimator.ofFloat(0F, 1F);
        valueAnimator.setDuration(Math.max(1L, duration));
        valueAnimator.setInterpolator(MuiAnim.EASE_OUT);
        anim = valueAnimator;
        valueAnimator.addUpdateListener(a -> {
            float p = (float) a.getAnimatedValue();
            progress = p;
            offset = target * p;
            int cell = (int) (resultIndex * p);
            if (cell != lastTick) {
                lastTick = cell;
                if (tick != null) tick.accept(cell);
            }
            invalidate();
        });
        valueAnimator.addListener(new AnimatorListener() {
            @Override
            public void onAnimationEnd(Animator animation) {
                offset = target;
                progress = 1F;
                running = false;
                invalidate();
                if (done != null) done.run();
            }
        });
        valueAnimator.start();
    }

    public void stop() {
        running = false;
        if (anim != null) {
            anim.cancel();
            anim = null;
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0F || h <= 0F) return;
        int save = c.save();
        c.clipRect(0F, 0F, w, h);

        if (running) drawAura(c, w, h);

        float y = (h - CELL_H) / 2F;
        for (int i = 0; i < reel.size(); i++) {
            float x = i * STEP + offset;
            if (x + CELL_W < -20F || x > w + 20F) continue;

            c.drawRoundRect(x, y, x + CELL_W, y + CELL_H, 12F, fill);
            c.drawRoundRect(x, y, x + CELL_W, y + CELL_H, 12F, stroke);

            ItemStack stack = reel.get(i);
            ImageDrawable icon = ItemIcons.drawable(stack);
            if (icon != null) {
                int iconSave = c.save();
                icon.setBounds(Math.round(x + 14F), Math.round(y + 10F),
                        Math.round(x + CELL_W - 14F), Math.round(y + 82F));
                icon.setAlpha(255);
                icon.draw(c);
                c.restoreToCount(iconSave);
            }

            if (stack != null && !stack.isEmpty()) {
                // Fresh layout per draw: a cached StaticLayout leaked its last draw
                // position into the next card, which made the counts slide down.
                StaticLayout layout = countLayout("\u00d7" + stack.getCount());
                if (layout != null) {
                    int textSave = c.save();
                    c.translate(x, y + CELL_H - 44F);
                    layout.draw(c);
                    c.restoreToCount(textSave);
                }
            }
        }

        // centre marker
        stroke.setColor(0xFF62D7FF);
        stroke.setStrokeWidth(2F);
        c.drawLine(w / 2F, 0F, w / 2F, h, stroke);
        stroke.setStrokeWidth(1F);
        stroke.setColor(0xFF1B3466);

        if (running) drawParticles(c, w, h);

        c.restoreToCount(save);
    }

    private void drawAura(Canvas c, float w, float h) {
        int color = primary();
        int alpha = 0x14 + tier * 4;
        float radius = h * (0.75F + tier * 0.08F);
        particlePaint.setShader(new RadialGradient(w / 2F, h / 2F, radius,
                new int[]{(alpha << 24) | (color & 0x00FFFFFF), 0x00000000},
                new float[]{0F, 1F}, Shader.TileMode.CLAMP, null));
        c.drawCircle(w / 2F, h / 2F, radius, particlePaint);
        particlePaint.setShader(null);
    }

    /** Rising sparks/confetti: count, speed and shapes grow with the case grade. */
    private void drawParticles(Canvas c, float w, float h) {
        int count = 12 + tier * 16;
        float t = progress;
        int primary = primary();
        int accent = accent();
        for (int i = 0; i < count; i++) {
            float speed = 0.7F + rnd(i * 17) * 1.6F;
            float life = (t * speed + rnd(i * 31)) % 1F;
            float px = rnd(i * 7) * w + (float) Math.sin(life * 6.283F + i * 1.7F) * 12F;
            float py = h + 10F - life * (h + 40F);
            float fade = (float) Math.sin(life * Math.PI);
            int alpha = Math.round(Math.max(0F, fade) * (70F + tier * 30F)
                    * (0.5F + 0.5F * rnd(i * 3)));
            int color = i % 5 == 0 ? accent : (i % 11 == 0 ? 0xFFFFD166 : primary);
            particlePaint.setColor((Math.min(alpha, 220) << 24) | (color & 0x00FFFFFF));
            particlePaint.setStrokeWidth(1.5F + tier * 0.2F);

            float size = 1.2F + rnd(i * 13) * (1.4F + tier * 0.4F);
            c.drawCircle(px, py, size, particlePaint);

            if (tier >= 1 && i % 3 == 0) {
                c.drawLine(px, py, px + 3F, py - 7F - tier * 2F, particlePaint);
            }
            if (tier >= 3 && i % 6 == 0) {
                int sparkle = c.save();
                c.rotate(life * 360F + i * 40F, px, py);
                c.drawRect(px - 2F, py - 2F, px + 2F, py + 2F, particlePaint);
                c.restoreToCount(sparkle);
            }
            if (tier >= 4 && i % 9 == 0) {
                c.drawLine(px - 5F, py, px + 5F, py, particlePaint);
                c.drawLine(px, py - 5F, px, py + 5F, particlePaint);
            }
        }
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

    private StaticLayout countLayout(String text) {
        try {
            return StaticLayout.builder(text, 0, text.length(), textPaint, Math.round(CELL_W))
                    .setAlignment(icyllis.modernui.text.Layout.Alignment.ALIGN_CENTER)
                    .setMaxLines(1).build();
        } catch (Throwable ignored) {
            return null;
        }
    }
}
