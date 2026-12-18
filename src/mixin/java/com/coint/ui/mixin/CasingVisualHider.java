package com.coint.ui.mixin;

import com.coint.blocks.stargate.client.StargateClientHiding;
import com.coint.economy.trade.ExchangerBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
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
 * Visually hides the five MV casings of an assembled Trading Automaton while keeping the real
 * blocks in the world (WAILA/Jade, collision, breaking and WAILA tooltips stay intact).
 *
 * <p>Forge's 9-argument {@code BlockRenderDispatcher.renderBatched} is the single seam used by
 * chunk tessellation; the vanilla 7-argument wrapper delegates to it. The project has no mixin
 * refmap, so the Forge-added method name is targeted with {@code remap = false} and the project
 * defaults to {@code defaultRequire: 0}.</p>
 */
@Mixin(value = BlockRenderDispatcher.class, remap = false)
public class CasingVisualHider {
    @Inject(
            method = "renderBatched(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/BlockAndTintGetter;Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;ZLnet/minecraft/util/RandomSource;Lnet/minecraftforge/client/model/data/ModelData;Lnet/minecraft/client/renderer/RenderType;)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0)
    private void coint$hideTradeMachineCasings(BlockState state, BlockPos pos,
                                               BlockAndTintGetter level, PoseStack poseStack,
                                               VertexConsumer consumer, boolean checkSides,
                                               RandomSource random, ModelData modelData,
                                               RenderType renderType, CallbackInfo ci) {
        try {
            if (ExchangerBlock.isHiddenCasingVisual(level, pos, state)
                    || StargateClientHiding.isHidden(pos)) {
                ci.cancel();
            }
        } catch (Throwable ignored) {
            // never break chunk rendering because of the visibility guard
        }
    }
}
