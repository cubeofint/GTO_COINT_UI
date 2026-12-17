package com.coint.economy.trade.client;

import com.coint.economy.trade.ExchangerBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

import java.util.HashMap;
import java.util.Map;

/**
 * World-space renderer of the Trading Machine Controller.
 *
 * <p>The controller is the middle-left cell of the 2×3×1 {@code CC/KC/CC} multiblock; the
 * {@code vend_terminal} model covers the whole structure and is lowered by one block so its
 * middle row lines up with the controller. When the machine is formed the plain controller
 * cube is hidden by the blockstate and this renderer draws the full animated terminal plus the
 * external info board on the right column; the five casing blocks stay real blocks (WAILA,
 * collision) while their visuals are skipped by {@code CasingVisualHider}.</p>
 */
public class ExchangerRenderer extends GeoBlockRenderer<ExchangerBlockEntity> {
    private static final Map<Long, Boolean> LAST_FORMED = new HashMap<>();

    public ExchangerRenderer() {
        super(new ExchangerModel());
    }

    /** Called when the client switches worlds. */
    static void clearFormedCache() {
        LAST_FORMED.clear();
    }

    @Override
    public void preRender(PoseStack poseStack, ExchangerBlockEntity animatable, BakedGeoModel model,
                          MultiBufferSource bufferSource, VertexConsumer buffer, boolean isReRender,
                          float partialTick, int packedLight, int packedOverlay,
                          float red, float green, float blue, float alpha) {
        if (!isReRender) {
            // The model is exported with its bottom at y=0 and spans ~3 blocks; the controller
            // sits in the middle row, so shift the whole terminal down by one block.
            poseStack.translate(0.0D, -1.0D, 0.0D);
        }
        super.preRender(poseStack, animatable, model, bufferSource, buffer, isReRender,
                partialTick, packedLight, packedOverlay, red, green, blue, alpha);
    }

    @Override
    public void renderRecursively(PoseStack poseStack, ExchangerBlockEntity animatable,
                                  GeoBone bone, RenderType renderType,
                                  MultiBufferSource bufferSource, VertexConsumer buffer,
                                  boolean isReRender, float partialTick, int packedLight,
                                  int packedOverlay, float red, float green, float blue,
                                  float alpha) {
        if (!animatable.isFormed()) return;
        super.renderRecursively(poseStack, animatable, bone, renderType, bufferSource, buffer,
                isReRender, partialTick, packedLight, packedOverlay, red, green, blue, alpha);
    }

    @Override
    public void renderFinal(PoseStack poseStack, ExchangerBlockEntity animatable,
                            BakedGeoModel model, MultiBufferSource bufferSource,
                            VertexConsumer buffer, float partialTick, int packedLight,
                            int packedOverlay, float red, float green, float blue, float alpha) {
        boolean previewWorld = animatable.getLevel()
                instanceof com.lowdragmc.lowdraglib.utils.TrackedDummyWorld;
        boolean formed = animatable.isFormed();
        if (!previewWorld) {
            ExchangerClientHooks.worldChangedCheck();
            BlockPos pos = animatable.getBlockPos();
            long key = pos.asLong();
            Boolean previous = LAST_FORMED.put(key, formed);
            if (previous == null ? formed : previous != formed) {
                ExchangerClientHooks.markSectionsDirty(pos);
            }
        }
        // Called by GeoRenderer#defaultRender after the pose stack has been restored, so the
        // board can build its own block-local matrix from the controller position/facing.
        if (formed) {
            ExchangerBoardArt.render(animatable, partialTick, poseStack, bufferSource);
        }
    }
}
