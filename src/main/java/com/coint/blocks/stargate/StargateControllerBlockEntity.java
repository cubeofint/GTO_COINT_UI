package com.coint.blocks.stargate;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Server-side structure checker for the Stargate.
 *
 * <p>When the whole frame matches, every block of it is dissolved (removed and remembered) so the
 * gate model can take the space; breaking the controller restores everything exactly as it was.</p>
 */
public class StargateControllerBlockEntity extends BlockEntity {
    private static final int CHECK_INTERVAL = 20;

    /** Structure cells relative to the controller: right, up, forward, block id. */
    public static final Object[][] STRUCTURE = {
            {-5, -6, -5, "gtocore:photonium_frame"},
            {-5, -6, -4, "gtocore:photonium_frame"},
            {-5, -6, -3, "gtocore:photonium_frame"},
            {-5, -6, -1, "gtocore:photonium_frame"},
            {-5, -6, 0, "gtocore:photonium_frame"},
            {-5, -6, 2, "gtocore:photonium_frame"},
            {-5, -6, 3, "gtocore:photonium_frame"},
            {-5, -6, 4, "gtocore:photonium_frame"},
            {-5, -5, -1, "gtocore:photonium_frame"},
            {-5, -5, 0, "gtocore:photonium_frame"},
            {-5, -4, -1, "gtocore:photonium_frame"},
            {-5, -4, 0, "gtocore:photonium_frame"},
            {-5, -3, -1, "gtocore:photonium_frame"},
            {-5, -3, 0, "gtocore:photonium_frame"},
            {-5, -2, -1, "gtocore:photonium_frame"},
            {-5, -2, 0, "gtocore:photonium_frame"},
            {-5, -1, -1, "gtocore:photonium_frame"},
            {-5, -1, 0, "gtocore:photonium_frame"},
            {-5, 0, -1, "gtocore:photonium_frame"},
            {-5, 0, 0, "gtocore:photonium_frame"},
            {-5, 1, -1, "gtocore:photonium_frame"},
            {-5, 1, 0, "gtocore:photonium_frame"},
            {-5, 2, -1, "gtocore:photonium_frame"},
            {-5, 2, 0, "gtocore:photonium_frame"},
            {-5, 3, -1, "gtocore:photonium_frame"},
            {-5, 3, 0, "gtocore:photonium_frame"},
            {-4, -6, -5, "gtocore:photonium_frame"},
            {-4, -6, -4, "gtocore:photonium_frame"},
            {-4, -6, -3, "gtocore:photonium_frame"},
            {-4, -6, -1, "gtocore:photonium_frame"},
            {-4, -6, 0, "gtocore:photonium_frame"},
            {-4, -6, 2, "gtocore:photonium_frame"},
            {-4, -6, 3, "gtocore:photonium_frame"},
            {-4, -6, 4, "gtocore:photonium_frame"},
            {-4, -5, -4, "gtocore:photonium_frame"},
            {-4, -5, -1, "gtocore:photonium_frame"},
            {-4, -5, 0, "gtocore:photonium_frame"},
            {-4, -5, 3, "gtocore:photonium_frame"},
            {-4, -4, -4, "gtocore:photonium_frame"},
            {-4, -4, -3, "gtocore:photonium_frame"},
            {-4, -4, -1, "gtocore:photonium_frame"},
            {-4, -4, 0, "gtocore:photonium_frame"},
            {-4, -4, 2, "gtocore:photonium_frame"},
            {-4, -4, 3, "gtocore:photonium_frame"},
            {-4, -3, -3, "gtocore:photonium_frame"},
            {-4, -3, -2, "gtocore:photonium_frame"},
            {-4, -3, -1, "gtocore:photonium_frame"},
            {-4, -3, 0, "gtocore:photonium_frame"},
            {-4, -3, 1, "gtocore:photonium_frame"},
            {-4, -3, 2, "gtocore:photonium_frame"},
            {-4, -2, -2, "gtocore:photonium_frame"},
            {-4, -2, -1, "gtocore:photonium_frame"},
            {-4, -2, 0, "gtocore:photonium_frame"},
            {-4, -2, 1, "gtocore:photonium_frame"},
            {-4, -1, -1, "gtocore:photonium_frame"},
            {-4, -1, 0, "gtocore:photonium_frame"},
            {-4, 0, -1, "gtocore:photonium_frame"},
            {-4, 0, 0, "gtocore:photonium_frame"},
            {-4, 1, -1, "gtocore:photonium_frame"},
            {-4, 1, 0, "gtocore:photonium_frame"},
            {-4, 2, -1, "gtocore:photonium_frame"},
            {-4, 2, 0, "gtocore:photonium_frame"},
            {-4, 3, -1, "gtocore:photonium_frame"},
            {-4, 3, 0, "gtocore:photonium_frame"},
            {-3, -6, -5, "gtocore:photonium_frame"},
            {-3, -6, -4, "gtocore:photonium_frame"},
            {-3, -6, -3, "gtocore:photonium_frame"},
            {-3, -6, 2, "gtocore:photonium_frame"},
            {-3, -6, 3, "gtocore:photonium_frame"},
            {-3, -6, 4, "gtocore:photonium_frame"},
            {-3, -4, 0, "coint_recipes:stargate_casing"},
            {-3, -3, 0, "coint_recipes:stargate_casing"},
            {-3, -2, 0, "coint_recipes:stargate_casing"},
            {-3, 1, -1, "gtocore:photonium_frame"},
            {-3, 1, 0, "gtocore:photonium_frame"},
            {-3, 3, -1, "gtocore:photonium_frame"},
            {-3, 3, 0, "gtocore:photonium_frame"},
            {-2, -5, 0, "coint_recipes:stargate_casing"},
            {-2, -1, 0, "coint_recipes:stargate_casing"},
            {-2, 2, -1, "gtocore:photonium_frame"},
            {-2, 2, 0, "gtocore:photonium_frame"},
            {-2, 3, -1, "gtocore:photonium_frame"},
            {-2, 3, 0, "gtocore:photonium_frame"},
            {-1, -6, 0, "coint_recipes:stargate_casing"},
            {-1, -6, 2, "gtocore:space_elevator_support"},
            {-1, -6, 3, "gtocore:space_elevator_support"},
            {-1, -6, 4, "gtocore:space_elevator_support"},
            {-1, -6, 5, "gtocore:space_elevator_support"},
            {-1, -5, 1, "gtocore:space_elevator_support"},
            {-1, -5, 2, "gtocore:space_elevator_support"},
            {-1, 0, 0, "coint_recipes:stargate_casing"},
            {0, -6, 0, "coint_recipes:stargate_casing"},
            {0, -6, 3, "gtocore:space_elevator_support"},
            {0, -6, 4, "gtocore:space_elevator_support"},
            {0, -6, 5, "gtocore:space_elevator_support"},
            {0, -5, 1, "gtocore:space_elevator_support"},
            {0, -5, 2, "gtocore:space_elevator_support"},
            {1, -6, 0, "coint_recipes:stargate_casing"},
            {1, -6, 2, "gtocore:space_elevator_support"},
            {1, -6, 3, "gtocore:space_elevator_support"},
            {1, -6, 4, "gtocore:space_elevator_support"},
            {1, -6, 5, "gtocore:space_elevator_support"},
            {1, -5, 1, "gtocore:space_elevator_support"},
            {1, -5, 2, "gtocore:space_elevator_support"},
            {1, 0, 0, "coint_recipes:stargate_casing"},
            {2, -5, 0, "coint_recipes:stargate_casing"},
            {2, -1, 0, "coint_recipes:stargate_casing"},
            {2, 2, -1, "gtocore:photonium_frame"},
            {2, 2, 0, "gtocore:photonium_frame"},
            {2, 3, -1, "gtocore:photonium_frame"},
            {2, 3, 0, "gtocore:photonium_frame"},
            {3, -6, -5, "gtocore:photonium_frame"},
            {3, -6, -4, "gtocore:photonium_frame"},
            {3, -6, -3, "gtocore:photonium_frame"},
            {3, -6, 2, "gtocore:photonium_frame"},
            {3, -6, 3, "gtocore:photonium_frame"},
            {3, -6, 4, "gtocore:photonium_frame"},
            {3, -4, 0, "coint_recipes:stargate_casing"},
            {3, -3, 0, "coint_recipes:stargate_casing"},
            {3, -2, 0, "coint_recipes:stargate_casing"},
            {3, 1, -1, "gtocore:photonium_frame"},
            {3, 1, 0, "gtocore:photonium_frame"},
            {3, 3, -1, "gtocore:photonium_frame"},
            {3, 3, 0, "gtocore:photonium_frame"},
            {4, -6, -5, "gtocore:photonium_frame"},
            {4, -6, -4, "gtocore:photonium_frame"},
            {4, -6, -3, "gtocore:photonium_frame"},
            {4, -6, -1, "gtocore:photonium_frame"},
            {4, -6, 0, "gtocore:photonium_frame"},
            {4, -6, 2, "gtocore:photonium_frame"},
            {4, -6, 3, "gtocore:photonium_frame"},
            {4, -6, 4, "gtocore:photonium_frame"},
            {4, -5, -4, "gtocore:photonium_frame"},
            {4, -5, -1, "gtocore:photonium_frame"},
            {4, -5, 0, "gtocore:photonium_frame"},
            {4, -5, 3, "gtocore:photonium_frame"},
            {4, -4, -4, "gtocore:photonium_frame"},
            {4, -4, -3, "gtocore:photonium_frame"},
            {4, -4, -1, "gtocore:photonium_frame"},
            {4, -4, 0, "gtocore:photonium_frame"},
            {4, -4, 2, "gtocore:photonium_frame"},
            {4, -4, 3, "gtocore:photonium_frame"},
            {4, -3, -3, "gtocore:photonium_frame"},
            {4, -3, -2, "gtocore:photonium_frame"},
            {4, -3, -1, "gtocore:photonium_frame"},
            {4, -3, 0, "gtocore:photonium_frame"},
            {4, -3, 1, "gtocore:photonium_frame"},
            {4, -3, 2, "gtocore:photonium_frame"},
            {4, -2, -2, "gtocore:photonium_frame"},
            {4, -2, -1, "gtocore:photonium_frame"},
            {4, -2, 0, "gtocore:photonium_frame"},
            {4, -2, 1, "gtocore:photonium_frame"},
            {4, -1, -1, "gtocore:photonium_frame"},
            {4, -1, 0, "gtocore:photonium_frame"},
            {4, 0, -1, "gtocore:photonium_frame"},
            {4, 0, 0, "gtocore:photonium_frame"},
            {4, 1, -1, "gtocore:photonium_frame"},
            {4, 1, 0, "gtocore:photonium_frame"},
            {4, 2, -1, "gtocore:photonium_frame"},
            {4, 2, 0, "gtocore:photonium_frame"},
            {4, 3, -1, "gtocore:photonium_frame"},
            {4, 3, 0, "gtocore:photonium_frame"},
            {5, -6, -5, "gtocore:photonium_frame"},
            {5, -6, -4, "gtocore:photonium_frame"},
            {5, -6, -3, "gtocore:photonium_frame"},
            {5, -6, -1, "gtocore:photonium_frame"},
            {5, -6, 0, "gtocore:photonium_frame"},
            {5, -6, 2, "gtocore:photonium_frame"},
            {5, -6, 3, "gtocore:photonium_frame"},
            {5, -6, 4, "gtocore:photonium_frame"},
            {5, -5, -1, "gtocore:photonium_frame"},
            {5, -5, 0, "gtocore:photonium_frame"},
            {5, -4, -1, "gtocore:photonium_frame"},
            {5, -4, 0, "gtocore:photonium_frame"},
            {5, -3, -1, "gtocore:photonium_frame"},
            {5, -3, 0, "gtocore:photonium_frame"},
            {5, -2, -1, "gtocore:photonium_frame"},
            {5, -2, 0, "gtocore:photonium_frame"},
            {5, -1, -1, "gtocore:photonium_frame"},
            {5, -1, 0, "gtocore:photonium_frame"},
            {5, 0, -1, "gtocore:photonium_frame"},
            {5, 0, 0, "gtocore:photonium_frame"},
            {5, 1, -1, "gtocore:photonium_frame"},
            {5, 1, 0, "gtocore:photonium_frame"},
            {5, 2, -1, "gtocore:photonium_frame"},
            {5, 2, 0, "gtocore:photonium_frame"},
            {5, 3, -1, "gtocore:photonium_frame"},
            {5, 3, 0, "gtocore:photonium_frame"},
    };

    private final Map<BlockPos, BlockState> dissolved = new LinkedHashMap<>();

    public StargateControllerBlockEntity(BlockPos pos, BlockState state) {
        super(StargateRegistry.CONTROLLER_BE.get(), pos, state);
    }

    public static void tick(StargateControllerBlockEntity gate) {
        Level level = gate.getLevel();
        if (level == null || level.isClientSide) return;
        if (level.getGameTime() % CHECK_INTERVAL != 0) return;

        BlockState state = gate.getBlockState();
        if (!(state.getBlock() instanceof StargateControllerBlock)) return;
        if (state.getValue(StargateControllerBlock.FORMED)) return;
        if (gate.matches(level)) {
            gate.dissolve(level);
        }
    }

    private boolean matches(Level level) {
        Direction facing = getBlockState().getValue(StargateControllerBlock.FACING);
        for (Object[] entry : STRUCTURE) {
            BlockPos pos = cell(facing, (Integer) entry[0], (Integer) entry[1], (Integer) entry[2]);
            Block block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation((String) entry[3]));
            if (block == null || !level.getBlockState(pos).is(block)) {
                StargateRegistration.debug("missing " + entry[3] + " at "
                        + pos.getX() + "," + pos.getY() + "," + pos.getZ());
                return false;
            }
        }
        return true;
    }

    private BlockPos cell(Direction facing, int right, int up, int forward) {
        return worldPosition.relative(facing.getClockWise(), right).above(up).relative(facing, forward);
    }

    private void dissolve(Level level) {
        Direction facing = getBlockState().getValue(StargateControllerBlock.FACING);
        for (Object[] entry : STRUCTURE) {
            BlockPos pos = cell(facing, (Integer) entry[0], (Integer) entry[1], (Integer) entry[2]);
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) continue;
            dissolved.put(pos, state);
            level.setBlock(pos, StargateRegistry.SHELL.get().defaultBlockState(), 2);
            if (level.getBlockEntity(pos) instanceof StargateShellBlockEntity shell) {
                shell.setController(worldPosition);
            }
        }
        level.setBlock(worldPosition,
                getBlockState().setValue(StargateControllerBlock.FORMED, true), 3);
        StargateRegistration.debug("structure dissolved, blocks=" + dissolved.size());
        setChanged();
    }

    /** Restores every dissolved block that has not been replaced by the player. */
    public void restore(Level level) {
        for (Map.Entry<BlockPos, BlockState> entry : dissolved.entrySet()) {
            BlockState current = level.getBlockState(entry.getKey());
            if (current.isAir() || current.is(StargateRegistry.SHELL.get())) {
                level.setBlock(entry.getKey(), entry.getValue(), 2);
            }
        }
        dissolved.clear();
        BlockState state = level.getBlockState(worldPosition);
        if (state.getBlock() instanceof StargateControllerBlock
                && state.getValue(StargateControllerBlock.FORMED)) {
            level.setBlock(worldPosition, state.setValue(StargateControllerBlock.FORMED, false), 3);
        }
        StargateRegistration.debug("structure restored");
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        ListTag list = new ListTag();
        for (Map.Entry<BlockPos, BlockState> entry : dissolved.entrySet()) {
            CompoundTag row = new CompoundTag();
            row.putLong("pos", entry.getKey().asLong());
            row.put("state", NbtUtils.writeBlockState(entry.getValue()));
            list.add(row);
        }
        tag.put("dissolved", list);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        dissolved.clear();
        ListTag list = tag.getList("dissolved", 10);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag row = list.getCompound(i);
            BlockPos pos = BlockPos.of(row.getLong("pos"));
            if (level == null) continue;
            BlockState state = NbtUtils.readBlockState(
                    level.holderLookup(net.minecraft.core.registries.Registries.BLOCK),
                    row.getCompound("state"));
            dissolved.put(pos, state);
        }
    }
}
