package com.coint.economy.trade.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** Client-only helpers for the trading machine: keeps hidden casing chunks in sync. */
public final class ExchangerClientHooks {
    private static Object lastLevel;

    private ExchangerClientHooks() {}

    /**
     * Marks every 16×16×16 section overlapping the 3×3×3 block cube around {@code pos} dirty.
     * Used when the controller's FORMED state (or the controller itself) changes so all casing
     * blocks of the 2×3×1 structure are re-tessellated with their hidden/shown visual state.
     */
    public static void markSectionsDirty(BlockPos pos) {
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (pos == null || level == null || mc.levelRenderer == null) return;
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
        lastLevel = level;
    }

    public static void worldChangedCheck() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != lastLevel) {
            lastLevel = mc.level;
            ExchangerRenderer.clearFormedCache();
        }
    }
}
