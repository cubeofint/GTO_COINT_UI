package com.coint.blocks.stargate;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Remembers which controller owns this shell, so breaking it restores the whole gate. */
public class StargateShellBlockEntity extends BlockEntity {
    private BlockPos controller;

    public StargateShellBlockEntity(BlockPos pos, BlockState state) {
        super(StargateRegistry.SHELL_BE.get(), pos, state);
    }

    public void setController(BlockPos controller) {
        this.controller = controller;
        setChanged();
    }

    /** Restores the gate, leaving this shell's cell empty so the structure stays broken. */
    public void restoreOwner(Level level) {
        if (controller == null) return;
        BlockEntity be = level.getBlockEntity(controller);
        if (be instanceof StargateMachineBlockEntity machine
                && machine.metaMachine instanceof StargateMachine gate) {
            gate.restore(worldPosition);
        } else if (be instanceof StargateControllerBlockEntity gate) {
            gate.restore(level);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (controller != null) tag.putLong("controller", controller.asLong());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        controller = tag.contains("controller") ? BlockPos.of(tag.getLong("controller")) : null;
    }
}
