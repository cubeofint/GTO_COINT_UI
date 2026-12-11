package com.coint.recipes;

import com.gregtechceu.gtceu.client.renderer.machine.WorkableCasingMachineRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** GT casing + animated front overlay for the COINT machines. */
public class CointRecipeRenderer extends WorkableCasingMachineRenderer {
    private final Block casing;

    public CointRecipeRenderer(ResourceLocation baseCasing, ResourceLocation overlayDir, Block casing) {
        super(baseCasing, overlayDir, false);
        this.casing = casing;
    }

    @Override
    public boolean isConnected(BlockAndTintGetter level, BlockState state, BlockPos pos,
                               BlockState neighborState, BlockPos neighborPos, Direction face) {
        return neighborState.is(casing)
                || super.isConnected(level, state, pos, neighborState, neighborPos, face);
    }
}
