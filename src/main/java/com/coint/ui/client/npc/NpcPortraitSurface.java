package com.coint.ui.client.npc;

import com.coint.ui.npc.NpcEntity;
import com.coint.ui.npc.NpcRegistry;
import com.mojang.blaze3d.systems.RenderSystem;
import icyllis.modernui.core.Context;
import icyllis.modernui.mc.MinecraftSurfaceView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.level.Level;

/** Live 3/4 portrait of the contract NPC for the board window. */
public final class NpcPortraitSurface extends MinecraftSurfaceView {

    private final NpcEntity dummy;
    private int surfaceW = 1;
    private int surfaceH = 1;

    public NpcPortraitSurface(Context context, String npcId) {
        super(context);
        Level level = Minecraft.getInstance().level;
        this.dummy = level == null ? null : NpcRegistry.NPC.get().create(level);
        if (dummy != null) {
            dummy.setNpcId(npcId == null || npcId.isBlank() ? "Engineer" : npcId);
            dummy.setNoAi(true);
            dummy.setNameTagVisible(false);
            dummy.setYRot(0.0F);
            dummy.setYHeadRot(0.0F);
            dummy.setYBodyRot(0.0F);
        }
        setRenderer(new Renderer() {
            @Override
            public void onSurfaceChanged(int width, int height) {
                surfaceW = Math.max(1, width);
                surfaceH = Math.max(1, height);
            }

            @Override
            public void onDraw(GuiGraphics graphics, int mouseX, int mouseY, float partialTick,
                               double guiScale, float alpha) {
                render(graphics, guiScale, alpha);
            }
        });
        setClickable(false);
        setFocusable(false);
    }

    private void render(GuiGraphics graphics, double guiScale, float alpha) {
        if (dummy == null) return;
        float gs = guiScale <= 0D ? 1F : (float) guiScale;
        int w = Math.round(surfaceW / gs);
        int h = Math.round(surfaceH / gs);
        int cx = Math.round(w * 0.5F);
        int feet = Math.round(h * 0.96F);
        int model = Math.max(16, Math.round(Math.min(w / 2.05F, h / 2.0F)));

        RenderSystem.setShaderColor(1F, 1F, 1F, Math.max(0F, Math.min(1F, alpha)));
        try {
            InventoryScreen.renderEntityInInventoryFollowsMouse(
                    graphics, cx, feet, model, -20F, 0F, dummy);
        } finally {
            RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
        }
    }
}
