package com.coint.ui.client.mui;

import icyllis.modernui.animation.AnimatorListener;
import icyllis.modernui.animation.Animator;
import icyllis.modernui.animation.ValueAnimator;
import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.graphics.Rect;
import icyllis.modernui.graphics.drawable.ImageDrawable;
import icyllis.modernui.text.StaticLayout;
import icyllis.modernui.text.TextPaint;
import icyllis.modernui.view.View;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;
import java.util.Map;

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
    private Map<String, String> rarityByItem = Map.of();
    private int resultIndex = 40;
    private float offset;
    private float targetOffset;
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

    public void setReel(List<ItemStack> stacks, int index, Map<String, String> rarityByItem) {
        reel = stacks == null ? List.of() : List.copyOf(stacks);
        this.rarityByItem = rarityByItem == null ? Map.of() : Map.copyOf(rarityByItem);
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
        targetOffset = target;
        offset = 0F;
        invalidate();
        ValueAnimator valueAnimator = ValueAnimator.ofFloat(0F, 1F);
        valueAnimator.setDuration(Math.max(1L, duration));
        // One smooth deceleration for every drop: no crawl-then-surge, which read as a jerk.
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

    /** Drop the previous reel after a result so the next open fills a fresh one. */
    public void clear() {
        stop();
        reel = List.of();
        rarityByItem = Map.of();
        offset = 0F;
        targetOffset = 0F;
        lastTick = -1;
        invalidate();
    }

    /** Jump straight to the winning cell (SPACE skip) without waiting for the animation. */
    public void finish() {
        stop();
        if (reel.isEmpty()) return;
        targetOffset = getWidth() / 2F - (resultIndex * STEP + CELL_W / 2F);
        offset = targetOffset;
        invalidate();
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

            ItemStack stack = reel.get(i);
            String rarity = rarity(stack);
            boolean legendary = "legendary".equals(rarity) || "mystical".equals(rarity);
            fill.setColor(switch (rarity) {
                case "mystical" -> 0xFF2A2210;
                case "legendary" -> 0xFF2A1414;
                case "epic" -> 0xFF241228;
                case "rare" -> 0xFF101E33;
                case "uncommon" -> 0xFF0C2318;
                default -> 0xFF151515;
            });
            stroke.setColor(switch (rarity) {
                case "mystical" -> 0xFFC9A45C;
                case "legendary" -> 0xFFC05A5A;
                case "epic" -> 0xFF9E4FA8;
                case "rare" -> 0xFF4F6FA8;
                case "uncommon" -> 0xFF2E9E5B;
                default -> 0xFF6E6E6E;
            });
            stroke.setStrokeWidth(legendary ? 2F : 1F);
            c.drawRoundRect(x, y, x + CELL_W, y + CELL_H, 12F, fill);
            c.drawRoundRect(x, y, x + CELL_W, y + CELL_H, 12F, stroke);

            ImageDrawable icon = ItemIcons.drawable(stack);
            if (icon != null) {
                int iconSave = c.save();
                Rect oldBounds = new Rect(icon.getBounds());
                boolean privilegeCard = stack != null && !stack.isEmpty()
                        && stack.getItem() == com.coint.ui.UiItems.PRIVILEGE_CARD.get();
                if (privilegeCard) {
                    icon.setBounds(Math.round(x + 9F), Math.round(y + 4F),
                            Math.round(x + CELL_W - 9F), Math.round(y + 86F));
                } else {
                    icon.setBounds(Math.round(x + 14F), Math.round(y + 10F),
                            Math.round(x + CELL_W - 14F), Math.round(y + 82F));
                }
                icon.setAlpha(255);
                icon.draw(c);
                icon.setBounds(oldBounds);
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

    private String rarity(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "common";
        return rarityByItem.getOrDefault(
                com.coint.ui.cases.CaseCatalog.stackRarityKey(stack), "common");
    }
}
