package com.coint.ui.client.mui;

import com.mojang.blaze3d.systems.RenderSystem;
import icyllis.modernui.animation.ValueAnimator;
import icyllis.modernui.core.Context;
import icyllis.modernui.mc.MinecraftSurfaceView;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;

/**
 * One reward icon flying from a card into the inventory area, drawn on top of the whole menu.
 *
 * <p>The surface covers the artboard and renders the real 3D item model at an interpolated
 * position: a short arc with a spring curve, shrinking and fading near the end.</p>
 */
public final class FlyingItemSurface extends MinecraftSurfaceView {
    private final ItemStack stack;
    private float startX, startY, endX, endY;
    private float progress;
    private float uiScale = 1F;
    private ValueAnimator anim;
    private Runnable onDone;

    public FlyingItemSurface(Context context, ItemStack stack) {
        super(context);
        this.stack = stack;
        setRenderer(new Renderer() {
            @Override
            public void onSurfaceChanged(int width, int height) {
            }

            @Override
            public void onDraw(GuiGraphics graphics, int mouseX, int mouseY, float partialTick,
                               double guiScale, float alpha) {
                draw(graphics, guiScale);
            }
        });
        setClickable(false);
        setFocusable(false);
    }

    /** Icon size follows "масштаб интерфейса". */
    public void setUiScale(float scale) {
        if (scale > 0F) uiScale = scale;
    }

    /** Absolute GUI coordinates for start and end. */
    public void fly(float fromX, float fromY, float toX, float toY, Runnable done) {
        this.startX = fromX;
        this.startY = fromY;
        this.endX = toX;
        this.endY = toY;
        this.onDone = done;
        if (anim != null) anim.cancel();
        anim = MuiAnim.spring(ValueAnimator.ofFloat(0F, 1F));
        anim.setDuration(620L);
        anim.addUpdateListener(a -> progress = (float) a.getAnimatedValue());
        anim.addListener(new icyllis.modernui.animation.AnimatorListener() {
            @Override
            public void onAnimationEnd(icyllis.modernui.animation.Animator animation) {
                if (onDone != null) onDone.run();
            }
        });
        anim.start();
    }

    private void draw(GuiGraphics graphics, double guiScale) {
        if (stack == null || stack.isEmpty() || progress <= 0F) return;
        if (!com.coint.ui.client.ClientPrefs.motionFx()) return;
        float p = progress;
        int[] location = new int[2];
        getLocationInWindow(location);
        float gs = guiScale <= 0D ? 1F : (float) guiScale;
        float baseX = location[0] / gs;
        float baseY = location[1] / gs;

        float x = startX + (endX - startX) * p;
        float y = startY + (endY - startY) * p - (float) Math.sin(p * Math.PI) * 46F;
        float scale = (2.2F - 0.9F * p) * uiScale;
        float alpha = p < 0.7F ? 1F : Math.max(0F, 1F - (p - 0.7F) / 0.3F);

        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(x - baseX, y - baseY, 400F);
        pose.scale(scale, scale, 1F);
        RenderSystem.setShaderColor(1F, 1F, 1F, alpha);
        graphics.renderItem(stack, 0, 0);
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
        pose.popPose();
    }
}
