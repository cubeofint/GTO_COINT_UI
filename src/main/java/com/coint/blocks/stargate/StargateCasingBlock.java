package com.coint.blocks.stargate;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * Stargate ring casing.
 *
 * <p>{@code formed=false} renders normally; {@code formed=true} renders nothing at all, which is
 * how the assembled multiblock "disappears" under the animated gate model.</p>
 */
public class StargateCasingBlock extends Block {
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");

    public StargateCasingBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FORMED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FORMED);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return state.getValue(FORMED) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }
}
