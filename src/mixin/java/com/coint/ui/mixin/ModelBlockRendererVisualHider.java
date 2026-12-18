package com.coint.ui.mixin;

import com.coint.blocks.stargate.client.StargateClientHiding;
import com.coint.economy.trade.ExchangerBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.data.ModelData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Second seam for hiding the five MV casings visually: Forge's direct
 * {@code ModelBlockRenderer.tesselateWithAO/WithoutAO} entry points are used by Embeddium's
 * Forge lighting pipeline and by some optimisation mods that bypass
 * {@code BlockRenderDispatcher.renderBatched}. Forge-added method names are targeted with
 * {@code remap = false} (the project has no mixin refmap).
 */
@Mixin(value = ModelBlockRenderer.class, remap = false)
public class ModelBlockRendererVisualHider {
    @Inject(
            method = "tesselateWithAO(Lnet/minecraft/world/level/BlockAndTintGetter;Lnet/minecraft/client/resources/model/BakedModel;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;ZLnet/minecraft/util/RandomSource;JILnet/minecraftforge/client/model/data/ModelData;Lnet/minecraft/client/renderer/RenderType;)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0)
    private void coint$hideCasingsWithAo(BlockAndTintGetter level, BakedModel model,
                                         BlockState state, BlockPos pos, PoseStack poseStack,
                                         VertexConsumer consumer, boolean checkSides,
                                         RandomSource random, long seed, int overlay,
                                         ModelData modelData, RenderType renderType,
                                         CallbackInfo ci) {
        try {
            if (ExchangerBlock.isHiddenCasingVisual(level, pos, state)
                    || StargateClientHiding.isHidden(pos)) {
                ci.cancel();
            }
        } catch (Throwable ignored) {
            // never break rendering
        }
    }

    @Inject(
            method = "tesselateWithoutAO(Lnet/minecraft/world/level/BlockAndTintGetter;Lnet/minecraft/client/resources/model/BakedModel;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;ZLnet/minecraft/util/RandomSource;JILnet/minecraftforge/client/model/data/ModelData;Lnet/minecraft/client/renderer/RenderType;)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0)
    private void coint$hideCasingsWithoutAo(BlockAndTintGetter level, BakedModel model,
                                            BlockState state, BlockPos pos, PoseStack poseStack,
                                            VertexConsumer consumer, boolean checkSides,
                                            RandomSource random, long seed, int overlay,
                                            ModelData modelData, RenderType renderType,
                                            CallbackInfo ci) {
        try {
            if (ExchangerBlock.isHiddenCasingVisual(level, pos, state)
                    || StargateClientHiding.isHidden(pos)) {
                ci.cancel();
            }
        } catch (Throwable ignored) {
            // never break rendering
        }
    }
}
