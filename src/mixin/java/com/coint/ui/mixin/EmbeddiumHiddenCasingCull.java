package com.coint.ui.mixin;

import com.coint.blocks.stargate.client.StargateClientHiding;
import com.coint.economy.trade.ExchangerBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Embeddium/Sodium counterpart of {@link HiddenCasingFaceCull}: its chunk mesher uses
 * {@code BlockOcclusionCache#shouldDrawSide} instead of vanilla {@code Block#shouldRenderFace}.
 * Faces next to hidden machine casings are kept so the world never opens up behind the model.
 */
@Pseudo
@Mixin(targets = "me.jellysquid.mods.sodium.client.render.chunk.compile.pipeline.BlockOcclusionCache",
        remap = false)
public class EmbeddiumHiddenCasingCull {
    @Inject(method = "shouldDrawSide", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void coint$keepFacesBesideHiddenCasings(BlockState state, BlockGetter level,
                                                    BlockPos pos, Direction direction,
                                                    CallbackInfoReturnable<Boolean> cir) {
        try {
            BlockPos neighborPos = pos.relative(direction);
            if (StargateClientHiding.isHidden(neighborPos)
                    || ExchangerBlock.isHiddenCasingVisual(level, neighborPos,
                    level.getBlockState(neighborPos))) {
                cir.setReturnValue(true);
            }
        } catch (Throwable ignored) {
            // never break chunk meshing
        }
    }
}
