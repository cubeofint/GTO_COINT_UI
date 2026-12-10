package com.coint.ui.client.mui;

import com.mojang.blaze3d.systems.RenderSystem;
import icyllis.modernui.core.Context;
import icyllis.modernui.mc.MinecraftSurfaceView;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;

/**
 * A tiny surface that draws one real item model (3D isometric, exactly like the inventory).
 * ModernUI scissors it to the view bounds, so this is cheap and stays in the view tree.
 *
 * <p>Surfaces are composited after the whole view tree, so a normal view can never be painted on
 * top of an item. Instead of hiding icons, the surface paints its model only outside the tooltip
 * rectangle (up to four scissored strips): the icon keeps every pixel around the card and the
 * tooltip reads as the topmost layer.</p>
 */
public final class ItemSurface extends MinecraftSurfaceView {
    private ItemStack stack;
    private int surfaceW = 1;
    private int surfaceH = 1;
    /** Draws the stack count like an inventory slot. Off by default: callers may show their own. */
    private boolean showCount;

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
     * Draws the stack count inside the icon, bottom-right, exactly like a vanilla inventory slot.
     *
     * <p>This is the only place where the count can live on top of a 3D model: the surface is a GL
     * overlay composited after the whole view tree, so a TextView above it would always be covered
     * by the item pixels.</p>
     */
    public void setShowCount(boolean show) {
        this.showCount = show;
    }

    private void draw(GuiGraphics g, double guiScale, float alpha) {
        if (stack == null || stack.isEmpty()) return;
        // Deterministic and coordinate-free: only the icon of the hovered card steps aside while
        // the tooltip card is open. Nothing else on the screen is touched.
        if (yielding && TooltipSurface.visibleAnywhere()) return;

        boolean motion = com.coint.ui.client.ClientPrefs.motionFx();
        tilt += ((motion ? targetTilt : 0F) - tilt) * 0.2F;
        if (Math.abs(tilt) < 0.05F) tilt = 0F;

        double scale = guiScale <= 0D ? 1D : guiScale;
        float w = surfaceW / (float) scale;
        float h = surfaceH / (float) scale;
        float size = Math.min(w, h) * 0.82F;
        float k = size / 16F;

        paint(g, w, h, size, k, alpha);
    }

    /** True while the owning card is hovered and the tooltip card is on screen. */
    public void setYielding(boolean value) {
        this.yielding = value;
    }

    private void strip(GuiGraphics g, int x1, int y1, int x2, int y2,
                       float w, float h, float size, float k, float alpha) {
        if (x2 <= x1 || y2 <= y1) return;
        g.enableScissor(x1, y1, x2, y2);
        paint(g, w, h, size, k, alpha);
        g.disableScissor();
    }

    /** Draws the model (and the stack count) once, in this surface's local coordinates. */
    private void paint(GuiGraphics g, float w, float h, float size, float k, float alpha) {
        RenderSystem.setShaderColor(1F, 1F, 1F, Math.max(0F, Math.min(1F, alpha)));
        g.pose().pushPose();
        g.pose().translate(w / 2F, h / 2F, 0F);

        // The model tilts on hover; the count stays upright, like a HUD element.
        g.pose().pushPose();
        g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(tilt));
        g.pose().translate(-size / 2F, -size / 2F, 0F);
        g.pose().scale(k, k, 1F);
        g.renderItem(stack, 0, 0);
        g.pose().popPose();

        if (showCount && stack.getCount() > 1) {
            g.pose().pushPose();
            g.pose().translate(-size / 2F, -size / 2F, 0F);
            g.pose().scale(k, k, 1F);
            drawCount(g, stack.getCount());
            g.pose().popPose();
        }

        g.pose().popPose();
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
    }

    /** Vanilla inventory placement: bottom-right of the 16x16 sprite, white with a drop shadow. */
    private static void drawCount(GuiGraphics g, int count) {
        String text = String.valueOf(count);
        var font = net.minecraft.client.Minecraft.getInstance().font;
        int width = font.width(text);
        g.pose().pushPose();
        g.pose().translate(0F, 0F, 200F);   // above the item quads
        g.drawString(font, text, 17 - width, 9, 0xFFFFFF, true);
        g.pose().popPose();
    }

    private static boolean intersects(float[] a, float[] b) {
        return a[0] < b[0] + b[2] && a[0] + a[2] > b[0]
                && a[1] < b[1] + b[3] && a[1] + a[3] > b[1];
    }

    /** {x, y, w, h} of this surface on screen in UI units, or {@code null} when not measurable. */
    private float[] appRect() {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc == null || mc.getWindow() == null || !isAttachedToWindow()) return null;
        double scale = mc.getWindow().getGuiScale();
        float gs = scale <= 0D ? 1F : (float) scale;
        int[] loc = new int[2];
        getLocationInWindow(loc);
        return new float[]{loc[0] / gs, loc[1] / gs, getWidth(), getHeight()};
    }

    /** Hover tilt in degrees, eased towards the requested angle. */
    public void setTilt(float degrees) {
        this.targetTilt = degrees;
    }

    private float tilt;
    private float targetTilt;
    private boolean yielding;
}
