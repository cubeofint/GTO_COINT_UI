package com.coint.ui.client.mui;

import com.coint.ui.integration.CosmeticPreview;
import com.mojang.blaze3d.systems.RenderSystem;
import icyllis.modernui.core.Context;
import icyllis.modernui.mc.MinecraftSurfaceView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.LivingEntity;

/**
 * Live 3/4 player preview inside the ModernUI view tree.
 * ModernUI translates/scissors this surface for us, the drawing happens in GUI units.
 */
public final class PreviewSurface extends MinecraftSurfaceView {
    private int surfaceW = 1;
    private int surfaceH = 1;

    public PreviewSurface(Context context) {
        super(context);
        setRenderer(new Renderer() {
            @Override
            public void onSurfaceChanged(int width, int height) {
                surfaceW = Math.max(1, width);
                surfaceH = Math.max(1, height);
            }

            @Override
            public void onDraw(GuiGraphics graphics, int mouseX, int mouseY, float partialTick,
                               double guiScale, float alpha) {
                renderPlayer(graphics, guiScale, alpha);
            }
        });
    }

    private void renderPlayer(GuiGraphics g, double guiScale, float alpha) {
        LivingEntity player = Minecraft.getInstance().player;
        if (player == null) return;

        float gs = guiScale <= 0D ? 1F : (float) guiScale;
        float w = surfaceW / gs;
        float h = surfaceH / gs;

        // Vanilla draws the model upward from (cx, feet): height ~= 1.8 * model.
        int cx = Math.round(w * 0.5F);
        int feet = Math.round(h * 0.95F);
        int model = Math.max(16, Math.round(Math.min(w / 2.1F, h / 2.05F)));

        Object snapshot = CosmeticPreview.begin(player.getUUID());
        try {
            RenderSystem.setShaderColor(1F, 1F, 1F, Math.max(0F, Math.min(1F, alpha)));
            // mouseX = -20 -> three-quarter pose.
            InventoryScreen.renderEntityInInventoryFollowsMouse(g, cx, feet, model, -20F, 0F, player);
        } catch (Throwable ignored) {
            // preview is optional
        } finally {
            CosmeticPreview.end(player.getUUID(), snapshot);
            RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
        }
    }
}
