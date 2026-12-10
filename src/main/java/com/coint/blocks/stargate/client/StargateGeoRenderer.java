package com.coint.blocks.stargate.client;

import com.coint.blocks.stargate.StargateMachineBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;
import com.mojang.blaze3d.vertex.VertexConsumer;

/**
 * Draws the gate model in place of the dissolved multiblock.
 *
 * <p>The model's ring top is at y≈164 units while the controller sits at the ring's top centre,
 * so the model is shifted down by that height and scaled to the 11x10x9 build footprint.</p>
 */
public class StargateGeoRenderer extends GeoBlockRenderer<StargateMachineBlockEntity> {
    private static final float SCALE = 0.72F;
    private static final float RING_TOP_UNITS = 164.0F;

    public StargateGeoRenderer() {
        super(new StargateModel());
        withScale(SCALE, SCALE);
    }

    @Override
    public void preRender(PoseStack poseStack, StargateMachineBlockEntity animatable,
                          BakedGeoModel model, MultiBufferSource bufferSource, VertexConsumer buffer,
                          boolean isReRender, float partialTick, int packedLight, int packedOverlay,
                          float red, float green, float blue, float alpha) {
        if (!isReRender) {
            // Controlled by the controller's block state: only assembled gates draw the model.
            poseStack.translate(0.0D, -RING_TOP_UNITS / 16.0D, 0.0D);
        }
        super.preRender(poseStack, animatable, model, bufferSource, buffer, isReRender, partialTick,
                packedLight, packedOverlay, red, green, blue, alpha);
    }

    @Override
    public RenderType getRenderType(StargateMachineBlockEntity animatable, net.minecraft.resources.ResourceLocation texture,
                                    MultiBufferSource bufferSource, float partialTick) {
        return RenderType.entityCutoutNoCull(texture);
    }
}
