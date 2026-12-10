package com.coint.cosmetics.client.renderer;

import com.coint.cosmetics.api.CosmeticCategory;
import com.coint.cosmetics.api.CosmeticItem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;

/**
 * Draws a worn cosmetic of one {@link CosmeticCategory}. The layer has already positioned the
 * pose stack at the cosmetic's placement; the renderer only draws the model.
 */
public interface CosmeticRenderer {
    CosmeticCategory category();

    void render(PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, float partialTick,
                CosmeticItem cosmetic, LivingEntity wearer);
}
