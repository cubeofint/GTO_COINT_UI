package com.coint.ui.mixin;

import com.coint.blocks.stargate.client.StargateClientHiding;
import com.coint.economy.trade.ExchangerBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Same behaviour as {@code BlockBehaviour.Properties#noOcclusion()} for the hidden MV casings of
 * an assembled Trading Automaton (the Boss Simulation Chamber casing uses the same trick): faces
 * of world blocks adjacent to hidden casing cells stay rendered, so model seams never reveal
 * missing world faces / the void behind the machine.
 */
@Mixin(value = Block.class, remap = false)
public class HiddenCasingFaceCull {
    @Inject(method = "m_152444_", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void coint$keepFacesBesideHiddenCasings(BlockState state, BlockGetter level,
                                                           BlockPos pos, Direction direction,
                                                           BlockPos neighborPos,
                                                           CallbackInfoReturnable<Boolean> cir) {
        try {
            if (StargateClientHiding.isHidden(neighborPos)
                    || ExchangerBlock.isHiddenCasingVisual(level, neighborPos,
                    level.getBlockState(neighborPos))) {
                cir.setReturnValue(true);
            }
        } catch (Throwable ignored) {
            // never break chunk rendering
        }
    }
}
