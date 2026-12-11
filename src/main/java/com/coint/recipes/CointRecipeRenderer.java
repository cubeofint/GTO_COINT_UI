package com.coint.recipes;

import com.gregtechceu.gtceu.client.renderer.machine.WorkableCasingMachineRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.Supplier;

/** GT casing + animated front overlay for the COINT machines. */
public class CointRecipeRenderer extends WorkableCasingMachineRenderer {
    private final Supplier<Block> casing;

    public CointRecipeRenderer(ResourceLocation baseCasing, ResourceLocation overlayDir, Supplier<Block> casing) {
        super(baseCasing, overlayDir, false);
        this.casing = casing;
    }

    @Override
    public boolean isConnected(BlockAndTintGetter level, BlockState state, BlockPos pos,
                               BlockState neighborState, BlockPos neighborPos, Direction face) {
        Block block = casing.get();
        return (block != null && neighborState.is(block))
                || super.isConnected(level, state, pos, neighborState, neighborPos, face);
    }
}
