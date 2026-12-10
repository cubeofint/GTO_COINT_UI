package com.coint.blocks.stargate.client;

import com.coint.blocks.stargate.StargateRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Client-only memory of the blocks a formed Stargate hides.
 *
 * <p>The server never replaces any block: it only tells the client which cells are covered by the
 * animated gate. Every tick the invisible stand-ins are re-applied, so a stray block update (for
 * example the one produced when a structure check invalidates and re-forms the machine) can never
 * leave the real structure rendered on top of the model.</p>
 */
public final class StargateClientHiding {
    /** Pos -> the real server-side state that must come back when the gate opens. */
    private static final Map<BlockPos, BlockState> HIDDEN = new HashMap<>();
    private static ClientLevel trackedLevel;

    private StargateClientHiding() {}

    public static void hide(List<BlockPos> positions, List<BlockState> states) {
        ClientLevel level = level();
        if (level == null) return;
        // A hide packet can arrive before the first client tick of this level: do not let the
        // level-change check in tick() wipe it.
        trackedLevel = level;
        for (int i = 0; i < positions.size(); i++) {
            BlockPos pos = positions.get(i);
            BlockState real = i < states.size() ? states.get(i) : level.getBlockState(pos);
            if (real.isAir()) continue;
            HIDDEN.put(pos, real);
            applyShell(level, pos);
        }
    }

    public static void show(List<BlockPos> positions, List<BlockState> states) {
        ClientLevel level = level();
        HIDDEN.keySet().removeAll(positions);
        if (level == null) return;
        for (int i = 0; i < positions.size(); i++) {
            BlockPos pos = positions.get(i);
            BlockState current = level.getBlockState(pos);
            if (!current.is(StargateRegistry.SHELL.get()) && !current.isAir()) continue;
            BlockState real = i < states.size() ? states.get(i) : Blocks.AIR.defaultBlockState();
            level.setBlock(pos, real, 2);
        }
    }

    /** True while this cell is covered by a formed gate (used to swallow right-clicks). */
    public static boolean isHidden(BlockPos pos) {
        return HIDDEN.containsKey(pos);
    }

    /** Re-applies the stand-ins; anything that leaked through a block update is hidden again. */
    public static void tick() {
        ClientLevel level = level();
        if (level != trackedLevel) {
            HIDDEN.clear();
            trackedLevel = level;
        }
        if (level == null || HIDDEN.isEmpty()) return;
        for (BlockPos pos : HIDDEN.keySet()) {
            BlockState current = level.getBlockState(pos);
            if (current.isAir() || current.is(StargateRegistry.SHELL.get())) continue;
            applyShell(level, pos);
        }
    }

    private static void applyShell(ClientLevel level, BlockPos pos) {
        if (!level.getBlockState(pos).is(StargateRegistry.SHELL.get())) {
            level.setBlock(pos, StargateRegistry.SHELL.get().defaultBlockState(), 2);
        }
    }

    private static ClientLevel level() {
        return Minecraft.getInstance().level;
    }

    public static void clear() {
        HIDDEN.clear();
        trackedLevel = null;
    }
}
