package com.coint.recipes;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Plain block entity for the generic COINT GT multiblocks (no GeckoLib/BER). */
public class CointRecipeMachineBlockEntity extends MetaMachineBlockEntity {
    protected CointRecipeMachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public static CointRecipeMachineBlockEntity create(BlockEntityType<?> type, BlockPos pos,
                                                       BlockState state) {
        return new CointRecipeMachineBlockEntity(type, pos, state);
    }
}
