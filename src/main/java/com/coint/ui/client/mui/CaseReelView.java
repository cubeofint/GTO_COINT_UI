package com.coint.ui.client.mui;

import icyllis.modernui.animation.AnimatorListener;
import icyllis.modernui.animation.Animator;
import icyllis.modernui.animation.ValueAnimator;
import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.graphics.drawable.ImageDrawable;
import icyllis.modernui.text.StaticLayout;
import icyllis.modernui.text.TextPaint;
import icyllis.modernui.view.View;
import net.minecraft.world.item.ItemStack;

import java.util.List;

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
    private final TextPaint textPaint = new TextPaint();

    private List<ItemStack> reel = List.of();
    private int resultIndex = 40;
    private float offset;
    private int lastTick = -1;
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
        final float target = getWidth() / 2F - (resultIndex * STEP + CELL_W / 2F);
        offset = 0F;
        invalidate();
        ValueAnimator valueAnimator = ValueAnimator.ofFloat(0F, 1F);
        valueAnimator.setDuration(Math.max(1L, duration));
        valueAnimator.setInterpolator(MuiAnim.EASE_OUT);
        anim = valueAnimator;
        valueAnimator.addUpdateListener(a -> {
            float p = (float) a.getAnimatedValue();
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
                invalidate();
                if (done != null) done.run();
            }
        });
        valueAnimator.start();
    }

    public void stop() {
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
                // Fresh layout per draw: a shared StaticLayout leaked its last draw position
                // into the next card, which made the counts slide down.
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

        c.restoreToCount(save);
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
