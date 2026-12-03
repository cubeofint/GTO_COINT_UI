package com.coint.ui.client.mui;

import icyllis.modernui.animation.AnimatorListener;
import icyllis.modernui.animation.Animator;
import icyllis.modernui.animation.ValueAnimator;
import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.graphics.drawable.ImageDrawable;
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
    private final Paint iconPaint = new Paint();
    private final Paint countPaint = new Paint();

    private List<ItemStack> reel = List.of();
    private int resultIndex = 40;
    private float offset;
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
        iconPaint.setAntiAlias(true);
        countPaint.setAntiAlias(false);
        countPaint.setStyle(Paint.Style.FILL);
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

    public void start(long duration, Runnable done) {
        stop();
        if (reel.isEmpty()) {
            if (done != null) done.run();
            return;
        }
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
                icon.setBounds(Math.round(x + 14F), Math.round(y + 10F),
                        Math.round(x + CELL_W - 14F), Math.round(y + 82F));
                icon.setAlpha(255);
                icon.draw(c);
            }

            if (stack != null && !stack.isEmpty()) {
                String count = "x" + stack.getCount();
                float scale = 2F;
                float tw = count.length() * 6F * scale - scale;
                drawPixelText(c, count, x + (CELL_W - tw) / 2F, y + CELL_H - 40F,
                        scale, 0xFFFFD166);
            }

            // rarity accent under the icon
            int accent = stack == null || stack.isEmpty() ? 0xFF2F6BD8 : 0xFF62D7FF;
            fill.setColor((0x33 << 24) | (accent & 0xFFFFFF));
            c.drawRoundRect(x + 14F, y + CELL_H - 24F, x + CELL_W - 14F,
                    y + CELL_H - 20F, 2F, fill);
            fill.setColor(0xFF0A1A33);
        }

        // centre marker
        stroke.setColor(0xFF62D7FF);
        stroke.setStrokeWidth(2F);
        c.drawLine(w / 2F, 0F, w / 2F, h, stroke);
        stroke.setStrokeWidth(1F);
        stroke.setColor(0xFF1B3466);

        c.restoreToCount(save);
    }

    /** Tiny 5x7 pixel font: digits and x only, enough for the reel count. */
    private void drawPixelText(Canvas c, String text, float x, float y, float scale, int color) {
        countPaint.setColor(color);
        float px = x;
        for (int i = 0; i < text.length(); i++) {
            String[] glyph = glyph(text.charAt(i));
            if (glyph != null) {
                for (int row = 0; row < 7; row++) {
                    String bits = glyph[row];
                    for (int col = 0; col < 5; col++) {
                        if (bits.charAt(col) != '1') continue;
                        float left = px + col * scale;
                        float top = y + row * scale;
                        c.drawRect(left, top, left + scale, top + scale, countPaint);
                    }
                }
            }
            px += 6F * scale;
        }
    }

    private static String[] glyph(char ch) {
        return switch (ch) {
            case '0' -> new String[]{"01110","10001","10011","10101","11001","10001","01110"};
            case '1' -> new String[]{"00100","01100","00100","00100","00100","00100","01110"};
            case '2' -> new String[]{"01110","10001","00001","00010","00100","01000","11111"};
            case '3' -> new String[]{"11110","00001","00001","01110","00001","00001","11110"};
            case '4' -> new String[]{"00010","00110","01010","10010","11111","00010","00010"};
            case '5' -> new String[]{"11111","10000","11110","00001","00001","10001","01110"};
            case '6' -> new String[]{"00110","01000","10000","11110","10001","10001","01110"};
            case '7' -> new String[]{"11111","00001","00010","00100","01000","01000","01000"};
            case '8' -> new String[]{"01110","10001","10001","01110","10001","10001","01110"};
            case '9' -> new String[]{"01110","10001","10001","01111","00001","00010","01100"};
            case 'x', 'X' -> new String[]{"10001","10001","01010","00100","01010","10001","10001"};
            default -> null;
        };
    }
}
