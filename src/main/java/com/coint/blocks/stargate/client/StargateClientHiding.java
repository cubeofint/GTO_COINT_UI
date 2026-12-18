package com.coint.blocks.stargate.client;

import com.coint.blocks.stargate.StargateRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Client-only memory of the blocks a formed Stargate hides.
 *
 * <p>The server never replaces any block: it only tells the client which cells are covered by the
 * animated gate. Like the trading machine's hidden casings, the real blocks stay untouched in the
 * client world; only their rendering is cancelled by the visual-hider mixins. That keeps WAILA /
 * Jade names, collision and breaking intact while the GeckoLib gate model replaces the visuals.</p>
 */
public final class StargateClientHiding {
    /** Pos -> the real server-side state covered by the gate. */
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
            boolean changed = !HIDDEN.containsKey(pos);
            HIDDEN.put(pos.immutable(), real);
            if (changed) markSectionsDirty(level, pos);
        }
    }

    public static void show(List<BlockPos> positions, List<BlockState> states) {
        ClientLevel level = level();
        HIDDEN.keySet().removeAll(positions);
        if (level == null) return;
        for (BlockPos pos : positions) {
            markSectionsDirty(level, pos);
        }
    }

    /** True while this cell is covered by a formed gate (visual hiding + right-click guard). */
    public static boolean isHidden(BlockPos pos) {
        return pos != null && HIDDEN.containsKey(pos);
    }

    /** Re-applies the visual hiding after a world change; real blocks never need restoring. */
    public static void tick() {
        ClientLevel level = level();
        if (level != trackedLevel) {
            HIDDEN.clear();
            trackedLevel = level;
        }
    }

    private static void markSectionsDirty(ClientLevel level, BlockPos pos) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.levelRenderer == null) return;
        int minX = (pos.getX() - 1) >> 4;
        int maxX = (pos.getX() + 1) >> 4;
        int minY = Math.max(level.getMinBuildHeight(), pos.getY() - 1) >> 4;
        int maxY = Math.min(level.getMaxBuildHeight() - 1, pos.getY() + 1) >> 4;
        int minZ = (pos.getZ() - 1) >> 4;
        int maxZ = (pos.getZ() + 1) >> 4;
        for (int sx = minX; sx <= maxX; sx++) {
            for (int sy = minY; sy <= maxY; sy++) {
                for (int sz = minZ; sz <= maxZ; sz++) {
                    mc.levelRenderer.setSectionDirty(sx, sy, sz);
                }
            }
        }
        lastLevel(level);
    }

    private static void lastLevel(ClientLevel level) {
        trackedLevel = level;
    }

    private static boolean isShell(BlockState state) {
        return state != null && state.is(StargateRegistry.SHELL.get());
    }

    private static ClientLevel level() {
        return Minecraft.getInstance().level;
    }

    public static void clear() {
        HIDDEN.clear();
        trackedLevel = null;
    }
}
