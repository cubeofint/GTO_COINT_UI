package com.coint.ui.client.npc;

import com.coint.ui.npc.NpcEntity;
import com.coint.ui.npc.NpcKind;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.EnumMap;
import java.util.Map;

/** Renders the stationary contract NPC with the skin of its logical id and a board-style nameplate. */
public final class NpcRenderer extends LivingEntityRenderer<NpcEntity, PlayerModel<NpcEntity>> {

    private static final Map<NpcKind, ResourceLocation> TEXTURES = new EnumMap<>(NpcKind.class);

    static {
        for (NpcKind kind : NpcKind.values()) {
            TEXTURES.put(kind, new ResourceLocation("coint_ui", kind.texture()));
        }
    }

    public NpcRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
        addLayer(new ItemInHandLayer<>(this, context.getItemInHandRenderer()));
    }

    @Override
    public ResourceLocation getTextureLocation(NpcEntity entity) {
        if (entity.isStatue()) {
            return StatueSkins.get(entity.getStatueUuid(), entity.getStatueName());
        }
        return TEXTURES.getOrDefault(NpcKind.of(entity.getNpcId()),
                TEXTURES.get(NpcKind.ENGINEER));
    }

    @Override
    protected boolean shouldShowName(NpcEntity entity) {
        return entity.isNameTagVisible();
    }

    @Override
    protected void renderNameTag(NpcEntity entity, Component ignored, PoseStack pose,
                                 MultiBufferSource buffer, int packedLight) {
        NpcNameTagArt.render(entity, pose, buffer);
    }
}
