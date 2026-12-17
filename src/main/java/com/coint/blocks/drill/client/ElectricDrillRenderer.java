package com.coint.blocks.drill.client;

import com.coint.blocks.drill.ElectricDrillBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

/** World-space GeckoLib renderer for the electric drill. */
public class ElectricDrillRenderer extends GeoBlockRenderer<ElectricDrillBlockEntity> {
    public ElectricDrillRenderer() {
        super(new ElectricDrillModel());
    }

    @Override
    public void preRender(PoseStack poseStack, ElectricDrillBlockEntity animatable, BakedGeoModel model,
                          MultiBufferSource bufferSource, VertexConsumer buffer, boolean isReRender,
                          float partialTick, int packedLight, int packedOverlay,
                          float red, float green, float blue, float alpha) {
        if (!isReRender) {
            // Exported Blockbench footprint is centered on x=-8 / z=+8; GeckoLib negates X and
            // adds (+0.5, 0, +0.5) in GeoBlockRenderer, so shift it back into the block cell.
            poseStack.translate(-0.5D, 0.0D, -0.5D);
        }
        super.preRender(poseStack, animatable, model, bufferSource, buffer, isReRender,
                partialTick, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
