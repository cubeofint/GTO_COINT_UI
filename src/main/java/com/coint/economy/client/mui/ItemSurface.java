package com.coint.economy.client.mui;

import com.mojang.blaze3d.systems.RenderSystem;
import icyllis.modernui.core.Context;
import icyllis.modernui.mc.MinecraftSurfaceView;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;

/**
 * A tiny surface that draws one real item model (3D isometric, exactly like the inventory).
 * ModernUI scissors it to the view bounds, so this is cheap and stays in the view tree.
 *
 * <p>Same implementation as COINT_UI's {@code ItemSurface} — proven in the BP/trade screens.</p>
 */
public final class ItemSurface extends MinecraftSurfaceView {
    private ItemStack stack;
    private int surfaceW = 1;
    private int surfaceH = 1;
    private String countText;

    public ItemSurface(Context context, ItemStack stack) {
        super(context);
        this.stack = stack;
        setRenderer(new Renderer() {
            @Override
            public void onSurfaceChanged(int width, int height) {
                surfaceW = Math.max(1, width);
                surfaceH = Math.max(1, height);
            }

            @Override
            public void onDraw(GuiGraphics graphics, int mouseX, int mouseY, float partialTick,
                               double guiScale, float alpha) {
                draw(graphics, guiScale, alpha);
            }
        });
    }

    /** Swap the rendered item without recreating the surface (avoids ghost frames on updates). */
    public void setStack(ItemStack stack) {
        this.stack = stack;
    }

    /**
     * Draws the amount inside the surface, bottom-right.
     *
     * <p>Minecraft surfaces are composited after the whole view tree, so a normal TextView with
     * the count is always covered by the item pixels. Drawing it here puts the number on top.</p>
     */
    public void setCountText(String text) {
        this.countText = text;
    }

    private void draw(GuiGraphics g, double guiScale, float alpha) {
        if (stack == null || stack.isEmpty()) return;
        float gs = guiScale <= 0D ? 1F : (float) guiScale;
        float w = surfaceW / gs;
        float h = surfaceH / gs;
        float size = Math.min(w, h) * 0.82F;
        float k = size / 16F;

        RenderSystem.setShaderColor(1F, 1F, 1F, Math.max(0F, Math.min(1F, alpha)));
        g.pose().pushPose();
        g.pose().translate((w - size) / 2F, (h - size) / 2F, 0F);
        g.pose().scale(k, k, 1F);
        g.renderItem(stack, 0, 0);
        g.pose().popPose();

        if (countText != null && !countText.isEmpty()) {
            var font = net.minecraft.client.Minecraft.getInstance().font;
            float textWidth = font.width(countText);
            g.pose().pushPose();
            g.pose().translate(0F, 0F, 200F);   // above the item quads
            g.drawString(font, countText, w - textWidth - 1F, h - 9F, 0xFFFFFF, true);
            g.pose().popPose();
        }
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
    }
}
