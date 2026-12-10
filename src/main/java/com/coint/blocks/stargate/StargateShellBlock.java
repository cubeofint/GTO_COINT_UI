package com.coint.blocks.stargate;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Invisible stand-in for a dissolved Stargate block.
 *
 * <p>Keeps the original collision so the gate still feels solid while the animated model is shown.
 * Breaking any shell invalidates the multiblock: the controller restores every original block and
 * the model disappears.</p>
 */
public class StargateShellBlock extends Block implements EntityBlock {

    public StargateShellBlock(Properties properties) {
        super(properties);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StargateShellBlockEntity(pos, state);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && !level.isClientSide
                && level.getBlockEntity(pos) instanceof StargateShellBlockEntity shell) {
            shell.restoreOwner(level);
        }
        super.onRemove(state, level, pos, newState, moved);
    }
}
