package com.coint.ui.mixin;

import com.coint.blocks.stargate.client.StargateClientHiding;
import com.coint.economy.trade.ExchangerBlock;
import me.jellysquid.mods.sodium.client.render.chunk.compile.ChunkBuildBuffers;
import me.jellysquid.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Embeddium/Sodium has its own chunk mesher that calls {@code BlockRenderer.renderModel} instead
 * of {@code BlockRenderDispatcher.renderBatched}. This hook hides the five casings of an
 * assembled Trading Automaton visually while keeping the blocks intact (WAILA, collision).
 * Optional: skipped cleanly when Embeddium/Sodium is not installed.
 */
@Pseudo
@Mixin(targets = "me.jellysquid.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderer",
        remap = false)
public class EmbeddiumCasingVisualHider {
    @Inject(method = "renderModel", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void coint$hideTradeMachineCasings(BlockRenderContext context,
                                               ChunkBuildBuffers buffers,
                                               CallbackInfo ci) {
        try {
            if (context != null
                    && (ExchangerBlock.isHiddenCasingVisual(context.localSlice(),
                    context.pos(), context.state()) || StargateClientHiding.isHidden(context.pos()))) {
                ci.cancel();
            }
        } catch (Throwable ignored) {
            // never break chunk meshing
        }
    }
}
