package com.coint.ui.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.renderer.entity.RenderBiped;
import net.minecraft.entity.EntityLiving;
import net.minecraft.util.ResourceLocation;

import com.coint.ui.npc.GtnhNpc;
import com.coint.ui.npc.NpcKind;

public final class NpcRenderer extends RenderBiped {

    public NpcRenderer() {
        super(new ModelBiped(0F, 0F, 64, 64), 0.35F);
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityLiving entity) {
        GtnhNpc npc = (GtnhNpc) entity;
        if (!npc.skinOwner()
            .isEmpty()) {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.theWorld != null) {
                for (Object e : mc.theWorld.playerEntities)
                    if (e instanceof AbstractClientPlayer player && player.getCommandSenderName()
                        .equalsIgnoreCase(npc.skinOwner())) {
                            return player.getLocationSkin();
                        }
            }
            ResourceLocation skin = AbstractClientPlayer.getLocationSkin(npc.skinOwner());
            AbstractClientPlayer.getDownloadImageSkin(skin, npc.skinOwner());
            return skin;
        }
        return new ResourceLocation(
            "coint_ui",
            NpcKind.of(npc.board())
                .texture());
    }

    @Override
    public void doRender(EntityLiving entity, double x, double y, double z, float yaw, float partialTick) {
        GtnhNpc npc = (GtnhNpc) entity;
        if (npc.isLabel()) {
            func_147906_a(npc, npc.getCommandSenderName(), x, y, z, 32);
        } else {
            super.doRender(entity, x, y, z, yaw, partialTick);
        }
    }
}
