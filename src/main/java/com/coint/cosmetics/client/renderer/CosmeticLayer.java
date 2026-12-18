package com.coint.cosmetics.client.renderer;

import com.coint.cosmetics.api.CosmeticAnchor;
import com.coint.cosmetics.api.CosmeticItem;
import com.coint.cosmetics.api.CosmeticPlacement;
import com.coint.cosmetics.api.CosmeticPlacementKey;
import com.coint.cosmetics.api.CosmeticVariants;
import com.coint.cosmetics.api.CosmeticCategory;
import com.coint.cosmetics.api.PaletteCosmetic;
import com.coint.cosmetics.client.ClientCosmeticCache;
import com.coint.cosmetics.client.ClientOffsetOverrides;
import com.coint.cosmetics.client.PaletteVariantContext;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.util.Map;

/**
 * Renders every worn cosmetic on the player. For each equipped category the layer moves the
 * pose stack to the cosmetic's {@link CosmeticPlacement} anchor and lets the category's
 * {@link CosmeticRenderer} draw the model.
 */
public class CosmeticLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    /**
     * Set by the menu to show a cosmetic the player has selected but not yet equipped.
     * When non-null it is drawn instead of whatever is actually worn in the previewed slot,
     * so donator items can be tried on for free without wearing them.
     */
    public static ItemStack PREVIEW_ITEM = null;

    public CosmeticLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        // Quality-of-life switch: keep the world readable and save FPS in busy hubs.
        if (player != net.minecraft.client.Minecraft.getInstance().player
                && com.coint.ui.client.ClientPrefs.hideOtherCosmetics()) {
            return;
        }
        Map<CosmeticCategory, ItemStack> worn = ClientCosmeticCache.getAll(player.getUUID());
        if (worn.isEmpty() && PREVIEW_ITEM == null || player.isInvisible()) {
            return;
        }

        // In the menu the selected-but-not-equipped item can be shown as a "phantom" preview.
        // When present it replaces whatever is really worn in the previewed slot.
        Map<CosmeticCategory, ItemStack> toRender = new java.util.EnumMap<>(CosmeticCategory.class);
        toRender.putAll(worn);
        if (PREVIEW_ITEM != null && PREVIEW_ITEM.getItem() instanceof CosmeticItem previewCosmetic) {
            // Replace the slot the selected item belongs to (medal anchor, badge anchor, ...).
            toRender.put(previewCosmetic.category(), PREVIEW_ITEM);
        }

        for (Map.Entry<CosmeticCategory, ItemStack> entry : toRender.entrySet()) {
            ItemStack stack = entry.getValue();
            if (!(stack.getItem() instanceof CosmeticItem cosmetic)) {
                continue;
            }
            CosmeticRenderer renderer = CosmeticRenderers.get(entry.getKey());
            if (renderer == null) {
                continue;
            }

            String cosmeticId = net.minecraftforge.registries.ForgeRegistries.ITEMS
                    .getKey(stack.getItem()).getPath();
            // Palette variants also drive placement (pet seats: head / left / right). Resolve
            // the active variant once from the worn stack so the tuned override key matches it.
            PaletteCosmetic.Variant variant = cosmetic instanceof PaletteCosmetic palette
                    ? CosmeticVariants.variantOfStack(stack, palette) : null;
            String variantId = variant == null ? null : variant.id();
            String placementKey = CosmeticPlacementKey.of(cosmeticId, variantId);
            CosmeticPlacement placement = cosmetic.placementForVariant(variantId);
            placement = com.coint.cosmetics.client.ClientPlacementSync.apply(placementKey, placement);
            placement = ClientOffsetOverrides.apply(placementKey, placement);
            poseStack.pushPose();
            switch (placement.anchor()) {
                case HEAD -> getParentModel().head.translateAndRotate(poseStack);
                case BODY -> getParentModel().body.translateAndRotate(poseStack);
                case NONE -> {
                    // Drawn at the player's position, no body part transform.
                }
            }
            // Gizmo at the anchor (neck/origin), not at the offset point: the geo vertices sit far
            // from their origin, so the raw placement origin lands near the player's feet.
            // Menu preview only - the axes must never leak into the world render.
            if (placementKey.equals(ClientOffsetOverrides.debugItem)
                    && com.coint.cosmetics.api.CosmeticPreviewState.PREVIEWING) {
                drawAxes(poseStack, bufferSource);
            }
            // Follower pets keep a lagged yaw: the whole offset is rotated back towards the
            // direction the pet was facing, so it swings around the player instead of being
            // glued to the body and snapping sideways. Must be applied BEFORE the translation,
            // otherwise the model would just spin in place.
            float followLag = cosmetic.followLag();
            if (followLag > 0.0F) {
                float targetYaw = Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot);
                float laggedYaw = PetYawLag.smooth(player.getUUID(), placementKey, targetYaw, followLag);
                float swing = Mth.wrapDegrees(laggedYaw - targetYaw);
                if (swing != 0.0F) {
                    poseStack.mulPose(Axis.YP.rotationDegrees(swing));
                }
            }
            poseStack.translate(placement.offsetX(), placement.offsetY(), placement.offsetZ());
            // Z first, then Y, then X. The entity renderer's pose is
            // R_y(180 - yBodyRot) * R_z(180), so for a world-aligned aura we undo it with
            // R_z(180) * R_y(yBodyRot - 180) - the order matters, swapping them doubles the yaw.
            float rotationY = placement.rotationY();
            if (entry.getKey() == CosmeticCategory.AURA) {
                rotationY = Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot) - 180.0F;
            }
            if (placement.rotationZ() != 0.0F) {
                poseStack.mulPose(Axis.ZP.rotationDegrees(placement.rotationZ()));
            }
            if (rotationY != 0.0F) {
                poseStack.mulPose(Axis.YP.rotationDegrees(rotationY));
            }
            if (placement.rotationX() != 0.0F) {
                poseStack.mulPose(Axis.XP.rotationDegrees(placement.rotationX()));
            }
            poseStack.scale(placement.scale(), placement.scale(), placement.scale());

            // Palette variants live on the stack, not on the shared item instance: publish the
            // variant for the duration of this render so the GeckoLib model picks the texture.
            if (variant != null) {
                PaletteVariantContext.set(variant.id());
            } else {
                PaletteVariantContext.clear();
            }

            // Defensive: a broken/unloaded model (common in large modpacks) must not crash the game.
            try {
                renderer.render(poseStack, bufferSource, packedLight, partialTick, cosmetic, player);
            } catch (Throwable t) {
                warnOnce("Failed to render cosmetic " + entry.getKey().id()
                        + " (" + cosmetic.getClass().getSimpleName() + "): " + t);
            } finally {
                PaletteVariantContext.clear();
            }
            poseStack.popPose();
        }
    }

    /**
     * Dev tuner gizmo: draws the local +X (red), +Y (green) and +Z (blue) axes at the model
     * origin, i.e. exactly the space the placement offsets are applied in.
     */
    private static void drawAxes(PoseStack poseStack, MultiBufferSource bufferSource) {
        com.mojang.blaze3d.vertex.VertexConsumer buffer =
                bufferSource.getBuffer(net.minecraft.client.renderer.RenderType.lines());
        PoseStack.Pose pose = poseStack.last();
        axis(buffer, pose, 1.0F, 0.0F, 0.0F, 1.0F, 0.30F, 0.30F);
        axis(buffer, pose, 0.0F, 1.0F, 0.0F, 0.35F, 1.0F, 0.40F);
        axis(buffer, pose, 0.0F, 0.0F, 1.0F, 0.40F, 0.60F, 1.0F);
    }

    private static void axis(com.mojang.blaze3d.vertex.VertexConsumer buffer, PoseStack.Pose pose,
                             float dx, float dy, float dz, float red, float green, float blue) {
        float length = 0.7F;
        buffer.vertex(pose.pose(), 0.0F, 0.0F, 0.0F)
                .color(red, green, blue, 1.0F)
                .normal(pose.normal(), dx, dy, dz)
                .endVertex();
        buffer.vertex(pose.pose(), dx * length, dy * length, dz * length)
                .color(red, green, blue, 1.0F)
                .normal(pose.normal(), dx, dy, dz)
                .endVertex();
    }

    private static final java.util.Set<String> WARNED = new java.util.HashSet<>();
    private static void warnOnce(String message) {
        if (WARNED.add(message)) {
            com.coint.cosmetics.CosmeticMod.LOGGER.warn("[CosmeticLayer] " + message);
        }
    }
}
