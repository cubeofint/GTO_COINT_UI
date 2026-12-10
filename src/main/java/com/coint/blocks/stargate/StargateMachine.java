package com.coint.blocks.stargate;

import com.coint.ui.CointUiMod;
import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Stargate controller machine.
 *
 * <p>When the pattern matches, every block of the multiblock (hull, frames, supports) is swapped
 * for an invisible collision shell and remembered; the animated gate model is rendered in that
 * space. Breaking a shell invalidates the structure and restores every original block.</p>
 */
public class StargateMachine extends WorkableElectricMultiblockMachine {
    private static final String NBT_DISSOLVED = "CointDissolved";

    private final Map<BlockPos, BlockState> dissolved = new LinkedHashMap<>();

    public StargateMachine(MetaMachineBlockEntity holder, Object... args) {
        super(holder, args);
    }

    /** Adds the animation test page to the standard GT machine UI. */
    @Override
    public void attachSideTabs(com.gregtechceu.gtceu.api.gui.fancy.TabsWidget tabs) {
        super.attachSideTabs(tabs);
        tabs.attachSubTab(new com.coint.blocks.stargate.client.StargateAnimationTab(this));
    }

    @Override
    public void onStructureFormed() {
        super.onStructureFormed();
        StargateRegistration.debug("GT machine formed at " + getPos());
        hideForClients();
    }

    @Override
    public void onStructureInvalid() {
        StargateRegistration.debug("GT machine invalid at " + getPos());
        showForClients();
        super.onStructureInvalid();
    }

    /** Positions of the whole structure relative to this controller. */
    public List<BlockPos> structureCells() {
        Direction facing = facingOf(getBlockState());
        List<BlockPos> cells = new ArrayList<>();
        for (Object[] entry : StargateControllerBlockEntity.STRUCTURE) {
            cells.add(cell(facing, (Integer) entry[0], (Integer) entry[1], (Integer) entry[2]));
        }
        return cells;
    }

    /** Client-only hiding: the blocks stay on the server, clients just stop rendering them. */
    private void hideForClients() {
        if (getLevel() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            com.coint.ui.network.BpNetwork.sendHideBlocks(serverLevel, structureCells());
        }
    }

    /** Sends the real states so clients reveal the structure again (no vanilla update race). */
    private void showForClients() {
        if (getLevel() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            com.coint.ui.network.BpNetwork.sendShowBlocks(serverLevel, structureCells());
        }
    }

    private void dissolve() {
        Level level = getLevel();
        if (level == null || level.isClientSide) return;
        if (!dissolved.isEmpty()) return;

        Direction facing = getBlockState().hasProperty(HorizontalDirectionalBlock.FACING)
                ? getBlockState().getValue(HorizontalDirectionalBlock.FACING)
                : Direction.NORTH;

        // Use the exported layout instead of GT's cache: the cache is not always populated when
        // the machine reports the structure as formed.
        for (Object[] entry : StargateControllerBlockEntity.STRUCTURE) {
            BlockPos pos = cell(facing, (Integer) entry[0], (Integer) entry[1], (Integer) entry[2]);
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || state.is(StargateRegistry.SHELL.get())) continue;
            dissolved.put(pos, state);
            level.setBlock(pos, StargateRegistry.SHELL.get().defaultBlockState(), 2);
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof StargateShellBlockEntity shell) {
                shell.setController(getPos());
            }
        }
        StargateRegistration.debug("GT machine dissolved blocks=" + dissolved.size()
                + " facing=" + facing + " controller=" + getPos());
        if (getHolder() != null) getHolder().setChanged();
    }


    /** Reads the horizontal facing by property name: GTCEu uses its own property instance. */
    public static net.minecraft.core.Direction facingOf(net.minecraft.world.level.block.state.BlockState state) {
        for (net.minecraft.world.level.block.state.properties.Property<?> property : state.getProperties()) {
            if ("facing".equals(property.getName())) {
                Object value = state.getValue(property);
                if (value instanceof net.minecraft.core.Direction direction) {
                    return direction;
                }
            }
        }
        return net.minecraft.core.Direction.NORTH;
    }

    private BlockPos cell(Direction facing, int right, int up, int forward) {
        return getPos().relative(facing.getClockWise(), right).above(up).relative(facing, forward);
    }

    public void restore() {
        restore(null);
    }

    /** Restores every block except {@code skip} (the shell the player just broke). */
    public void restore(BlockPos skip) {
        Level level = getLevel();
        if (level == null || level.isClientSide) {
            dissolved.clear();
            return;
        }
        for (Map.Entry<BlockPos, BlockState> entry : dissolved.entrySet()) {
            if (skip != null && entry.getKey().equals(skip)) continue;
            BlockState current = level.getBlockState(entry.getKey());
            if (current.isAir() || current.is(StargateRegistry.SHELL.get())) {
                level.setBlock(entry.getKey(), entry.getValue(), 2);
            }
        }
        if (!dissolved.isEmpty()) {
            StargateRegistration.debug("GT machine restored blocks=" + dissolved.size());
        }
        dissolved.clear();
        if (getHolder() != null) getHolder().setChanged();
    }

    @Override
    public void saveCustomPersistedData(CompoundTag tag, boolean forDrop) {
        super.saveCustomPersistedData(tag, forDrop);
        ListTag list = new ListTag();
        for (Map.Entry<BlockPos, BlockState> entry : dissolved.entrySet()) {
            CompoundTag row = new CompoundTag();
            row.putLong("pos", entry.getKey().asLong());
            row.put("state", NbtUtils.writeBlockState(entry.getValue()));
            list.add(row);
        }
        tag.put(NBT_DISSOLVED, list);
    }

    @Override
    public void loadCustomPersistedData(CompoundTag tag) {
        super.loadCustomPersistedData(tag);
        dissolved.clear();
        ListTag list = tag.getList(NBT_DISSOLVED, 10);
        Level level = getLevel();
        if (level == null) return;
        for (int i = 0; i < list.size(); i++) {
            CompoundTag row = list.getCompound(i);
            BlockPos pos = BlockPos.of(row.getLong("pos"));
            BlockState state = NbtUtils.readBlockState(
                    level.holderLookup(net.minecraft.core.registries.Registries.BLOCK),
                    row.getCompound("state"));
            dissolved.put(pos, state);
        }
    }
}
