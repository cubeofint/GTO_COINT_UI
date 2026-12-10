package com.coint.blocks.stargate;

import com.coint.blocks.core.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Server-side structure checker for the Stargate ring. */
public class StargateControllerBlockEntity extends BlockEntity {
    private static final int CHECK_INTERVAL = 20;

    public StargateControllerBlockEntity(BlockPos pos, BlockState state) {
        super(StargateRegistry.CONTROLLER_BE.get(), pos, state);
    }

    public static void tick(StargateControllerBlockEntity gate) {
        Level level = gate.getLevel();
        if (level == null || level.isClientSide) return;
        if (level.getGameTime() % CHECK_INTERVAL != 0) return;

        BlockState state = gate.getBlockState();
        if (!(state.getBlock() instanceof StargateControllerBlock)) return;
        boolean complete = StargateControllerBlock.ringComplete(level, gate.worldPosition,
                state.getValue(StargateControllerBlock.FACING));
        if (complete != state.getValue(StargateControllerBlock.FORMED)) {
            applyRing(level, gate.worldPosition,
                    state.getValue(StargateControllerBlock.FACING), complete, true);
        }
    }

    /**
     * Flips {@code formed} on the controller and on every casing of the ring.
     *
     * @param touchController false while the controller block itself is being removed
     */
    public static void applyRing(Level level, BlockPos controller, Direction facing,
                                 boolean formed, boolean touchController) {
        Direction right = facing.getClockWise();
        for (int row = 0; row < StargateControllerBlock.RING.length; row++) {
            for (int col = 0; col < StargateControllerBlock.RING[row].length(); col++) {
                if (StargateControllerBlock.RING[row].charAt(col) != 'C') continue;
                BlockPos cell = controller.relative(right, col - StargateControllerBlock.CONTROLLER_COL)
                        .above(row - StargateControllerBlock.CONTROLLER_ROW);
                BlockState casing = level.getBlockState(cell);
                if (casing.is(ModBlocks.STARGATE_CASING.get())
                        && casing.getValue(StargateCasingBlock.FORMED) != formed) {
                    level.setBlock(cell, casing.setValue(StargateCasingBlock.FORMED, formed), 3);
                }
            }
        }
        if (touchController) {
            BlockState state = level.getBlockState(controller);
            if (state.getBlock() instanceof StargateControllerBlock
                    && state.getValue(StargateControllerBlock.FORMED) != formed) {
                level.setBlock(controller, state.setValue(StargateControllerBlock.FORMED, formed), 3);
            }
        }
    }
}
