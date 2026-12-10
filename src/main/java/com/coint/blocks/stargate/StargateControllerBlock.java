package com.coint.blocks.stargate;

import com.coint.blocks.core.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import org.jetbrains.annotations.Nullable;

/**
 * Stargate controller block.
 *
 * <p>Placed at the top centre of the ring (the "K" cell of the pattern). Every second the block
 * entity checks the 7x7 ring; when it matches, the controller and every ring casing switch to
 * {@code formed=true} and stop rendering, so the animated gate model can take the space.</p>
 */
public class StargateControllerBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");

    /** Ring layout, bottom row first; the controller sits at row 6, column 3. */
    public static final String[] RING = {
            "  CCC  ",
            " C   C ",
            "C     C",
            "C     C",
            "C     C",
            " C   C ",
            "  CKC  ",
    };
    public static final int CONTROLLER_ROW = 6;
    public static final int CONTROLLER_COL = 3;

    public StargateControllerBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState()
                .setValue(FACING, Direction.NORTH)
                .setValue(FORMED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FORMED);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return state.getValue(FORMED) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    @Override
    public net.minecraft.world.InteractionResult use(BlockState state, net.minecraft.world.level.Level level,
                                                     BlockPos pos, net.minecraft.world.entity.player.Player player,
                                                     net.minecraft.world.InteractionHand hand,
                                                     net.minecraft.world.phys.BlockHitResult hit) {
        if (level.isClientSide) {
            net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(
                    net.minecraftforge.api.distmarker.Dist.CLIENT,
                    () -> () -> com.coint.blocks.stargate.client.StargateScreen.open(pos, state));
            return net.minecraft.world.InteractionResult.SUCCESS;
        }
        return net.minecraft.world.InteractionResult.CONSUME;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StargateControllerBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return (lvl, pos, st, be) -> {
            if (be instanceof StargateControllerBlockEntity gate) StargateControllerBlockEntity.tick(gate);
        };
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && !level.isClientSide && state.getValue(FORMED)) {
            StargateControllerBlockEntity.applyRing(level, pos, state.getValue(FACING), false, false);
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    /** True when every 'C' cell of the ring currently holds the Stargate casing. */
    public static boolean ringComplete(Level level, BlockPos controller, Direction facing) {
        Direction right = facing.getClockWise();
        for (int row = 0; row < RING.length; row++) {
            for (int col = 0; col < RING[row].length(); col++) {
                if (RING[row].charAt(col) != 'C') continue;
                BlockPos cell = controller.relative(right, col - CONTROLLER_COL)
                        .above(row - CONTROLLER_ROW);
                if (!level.getBlockState(cell).is(ModBlocks.STARGATE_CASING.get())) {
                    StargateRegistration.debug("ring mismatch row=" + row + " col=" + col
                            + " at " + cell.getX() + "," + cell.getY() + "," + cell.getZ()
                            + " got " + net.minecraftforge.registries.ForgeRegistries.BLOCKS
                            .getKey(level.getBlockState(cell).getBlock()));
                    return false;
                }
            }
        }
        return true;
    }
}
