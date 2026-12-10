package com.coint.ui.client.npc;

import com.coint.ui.npc.NpcEntity;
import com.coint.ui.npc.NpcKind;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

import java.util.EnumMap;
import java.util.Map;

/** Renders the stationary contract NPC with the skin of its logical id and a two-line nameplate. */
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
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.distanceToSqr(entity) > 32.0D * 32.0D) return;

        String id = entity.getNpcId();
        NpcKind kind = NpcKind.of(id);
        boolean statue = entity.isStatue();
        Component name = statue
                ? Component.literal(entity.getStatueName())
                : kind.matches(id) ? Component.literal(com.coint.ui.client.L10n.tr(kind.nameKey()))
                : Component.literal(id);
        name = name.copy().withStyle(net.minecraft.ChatFormatting.BOLD);
        boolean statueSubtitle = statue && !entity.getStatueSubtitle().isBlank();
        Component role = statue
                ? (statueSubtitle ? TextLabelRenderer.parse(entity.getStatueSubtitle())
                        : Component.empty())
                : Component.literal(com.coint.ui.client.L10n.tr(kind.subtitleKey()));

        pose.pushPose();
        pose.translate(0.0D, entity.getBbHeight() + 0.85D, 0.0D);
        pose.mulPose(this.entityRenderDispatcher.cameraOrientation());
        pose.scale(-0.025F, -0.025F, 0.025F);
        Matrix4f matrix = pose.last().pose();

        Font font = mc.font;
        float maxWidth = Math.max(font.width(name), font.width(role));
        float pad = 5.0F;
        float top = -4.0F;
        float bottom = statue && !statueSubtitle ? 10.0F : 22.0F;
        Matrix4f bgMatrix = pose.last().pose();
        VertexConsumer background = buffer.getBuffer(RenderType.textBackgroundSeeThrough());
        int bgColor = 0xA0000000;
        background.vertex(bgMatrix, -maxWidth / 2.0F - pad, top, -0.01F).color(bgColor).uv2(0, 0xF000F0).endVertex();
        background.vertex(bgMatrix, -maxWidth / 2.0F - pad, bottom, -0.01F).color(bgColor).uv2(0, 0xF000F0).endVertex();
        background.vertex(bgMatrix, maxWidth / 2.0F + pad, bottom, -0.01F).color(bgColor).uv2(0, 0xF000F0).endVertex();
        background.vertex(bgMatrix, maxWidth / 2.0F + pad, top, -0.01F).color(bgColor).uv2(0, 0xF000F0).endVertex();
        if (buffer instanceof MultiBufferSource.BufferSource source) {
            source.endBatch(RenderType.textBackgroundSeeThrough());
        }

        font.drawInBatch(name, -font.width(name) / 2.0F, 0.0F, 0xFF000000 | kind.nameColor(),
                false, matrix, buffer, Font.DisplayMode.SEE_THROUGH, 0, 0xF000F0);
        if (!statue || statueSubtitle) {
            font.drawInBatch(role, -font.width(role) / 2.0F, 10.0F,
                    statueSubtitle ? 0xFFFFFFFF : 0xFF000000 | kind.accent(),
                    false, matrix, buffer, Font.DisplayMode.SEE_THROUGH, 0, 0xF000F0);
        }
        pose.popPose();
    }
}
