package com.coint.ui.cases;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Digital case counts. This is a temporary local source of truth until the website API is
 * connected; cases are not items, so there is nothing to duplicate or trade.
 */
public final class CaseInventory {
    private static final String ROOT = "coint_ui_cases";
    private static final String COUNTS = "counts";
    private static final String GUARANTEE = "guarantee";

    private CaseInventory() {
    }

    public static int count(Player player, String caseId) {
        if (player == null || caseId == null || caseId.isBlank()) return 0;
        CompoundTag counts = counts(player);
        return counts == null ? 0 : Math.max(0, counts.getInt(caseId));
    }

    public static void add(Player player, String caseId, int delta) {
        if (player == null || caseId == null || caseId.isBlank() || delta == 0) return;
        CompoundTag counts = counts(player, true);
        if (counts == null) return;
        int next = Math.max(0, counts.getInt(caseId) + delta);
        if (next == 0) counts.remove(caseId);
        else counts.putInt(caseId, next);
        if (delta > 0 && player instanceof net.minecraft.server.level.ServerPlayer online) {
            com.coint.ui.metrics.MetricsData.caseReceived(online, caseId, delta);
        }
    }

    public static boolean consume(Player player, String caseId) {
        CompoundTag counts = counts(player);
        if (counts == null || caseId == null) return false;
        int current = counts.getInt(caseId);
        if (current <= 0) return false;
        if (current == 1) counts.remove(caseId);
        else counts.putInt(caseId, current - 1);
        return true;
    }

    public static Map<String, Integer> snapshot(Player player) {
        Map<String, Integer> out = new LinkedHashMap<>();
        CompoundTag counts = counts(player);
        if (counts == null) return out;
        for (String key : counts.getAllKeys()) {
            int value = counts.getInt(key);
            if (value > 0) out.put(key, value);
        }
        return out;
    }

    public static void copy(Player from, Player to) {
        if (from == null || to == null) return;
        CompoundTag source = from.getPersistentData().getCompound(ROOT);
        if (source.isEmpty()) return;
        to.getPersistentData().put(ROOT, source.copy());
    }

    /* --------------------------------------------------------------- guarantee */

    /** Opens since the last legendary for this case (0..limit). */
    public static int pity(Player player, String caseId) {
        if (player == null || caseId == null || caseId.isBlank()) return 0;
        CompoundTag root = root(player);
        if (root == null || !root.contains(GUARANTEE, Tag.TAG_COMPOUND)) return 0;
        return Math.max(0, root.getCompound(GUARANTEE).getInt(caseId));
    }

    public static void setPity(Player player, String caseId, int value) {
        if (player == null || caseId == null || caseId.isBlank()) return;
        CompoundTag root = root(player, true);
        if (root == null) return;
        CompoundTag guarantee = root.contains(GUARANTEE, Tag.TAG_COMPOUND)
                ? root.getCompound(GUARANTEE) : new CompoundTag();
        if (value <= 0) guarantee.remove(caseId);
        else guarantee.putInt(caseId, value);
        root.put(GUARANTEE, guarantee);
    }

    private static CompoundTag root(Player player) {
        CompoundTag data = player.getPersistentData();
        return data.contains(ROOT, Tag.TAG_COMPOUND) ? data.getCompound(ROOT) : null;
    }

    private static CompoundTag root(Player player, boolean create) {
        CompoundTag data = player.getPersistentData();
        if (!data.contains(ROOT, Tag.TAG_COMPOUND)) {
            if (!create) return null;
            data.put(ROOT, new CompoundTag());
        }
        return data.getCompound(ROOT);
    }

    private static CompoundTag counts(Player player) {
        CompoundTag data = player.getPersistentData();
        if (!data.contains(ROOT, Tag.TAG_COMPOUND)) return null;
        CompoundTag root = data.getCompound(ROOT);
        if (!root.contains(COUNTS, Tag.TAG_COMPOUND)) return null;
        return root.getCompound(COUNTS);
    }

    private static CompoundTag counts(Player player, boolean create) {
        CompoundTag data = player.getPersistentData();
        if (!data.contains(ROOT, Tag.TAG_COMPOUND)) {
            if (!create) return null;
            data.put(ROOT, new CompoundTag());
        }
        CompoundTag root = data.getCompound(ROOT);
        if (!root.contains(COUNTS, Tag.TAG_COMPOUND)) {
            if (!create) return null;
            root.put(COUNTS, new CompoundTag());
        }
        return root.getCompound(COUNTS);
    }
}
