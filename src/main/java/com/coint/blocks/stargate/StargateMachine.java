package com.coint.blocks.stargate;

import com.coint.blocks.core.ModBlocks;
import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;
import it.unimi.dsi.fastutil.longs.LongIterator;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Stargate controller.
 *
 * <p>Follows the Boss Simulation Chamber approach: when the pattern matches, every ring casing
 * flips to {@code formed=true} and stops rendering, the multiblock parts are hidden by the client
 * render hook, and the animated gate model takes over the space.</p>
 */
public class StargateMachine extends WorkableElectricMultiblockMachine {

    public StargateMachine(MetaMachineBlockEntity holder, Object... args) {
        super(holder, args);
    }

    @Override
    public void onStructureFormed() {
        super.onStructureFormed();
        setRingFormed(true);
    }

    @Override
    public void onStructureInvalid() {
        setRingFormed(false);
        super.onStructureInvalid();
    }

    private void setRingFormed(boolean formed) {
        Level level = getLevel();
        if (level == null || level.isClientSide || getMultiblockState() == null) return;
        LongIterator iterator = getMultiblockState().cache.iterator();
        while (iterator.hasNext()) {
            BlockPos pos = BlockPos.of(iterator.nextLong());
            BlockState state = level.getBlockState(pos);
            if (state.is(ModBlocks.STARGATE_CASING.get())
                    && state.hasProperty(StargateCasingBlock.FORMED)
                    && state.getValue(StargateCasingBlock.FORMED) != formed) {
                level.setBlock(pos, state.setValue(StargateCasingBlock.FORMED, formed), 2);
            }
        }
        BlockState controller = level.getBlockState(getPos());
        level.sendBlockUpdated(getPos(), controller, controller, 2);
    }
}
