package com.coint.ui.cases;

import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;

import com.coint.ui.forge.PlayerData;

/**
 * Digital case counts. This is a temporary local source of truth until the website API is
 * connected; cases are not items, so there is nothing to duplicate or trade.
 */
public final class CaseInventory {

    private static final String ROOT = "coint_ui_cases";
    private static final String COUNTS = "counts";

    private CaseInventory() {}

    public static int count(EntityPlayer player, String caseId) {
        if (player == null || caseId == null || caseId.isBlank()) return 0;
        NBTTagCompound counts = counts(player);
        return counts == null ? 0 : Math.max(0, counts.getInteger(caseId));
    }

    public static void add(EntityPlayer player, String caseId, int delta) {
        if (player == null || caseId == null || caseId.isBlank() || delta == 0) return;
        NBTTagCompound counts = counts(player, true);
        if (counts == null) return;
        int next = Math.max(0, (int) Math.min(Integer.MAX_VALUE, (long) counts.getInteger(caseId) + delta));
        if (next == 0) counts.removeTag(caseId);
        else counts.setInteger(caseId, next);
    }

    public static boolean consume(EntityPlayer player, String caseId) {
        NBTTagCompound counts = counts(player);
        if (counts == null || caseId == null) return false;
        int current = counts.getInteger(caseId);
        if (current <= 0) return false;
        if (current == 1) counts.removeTag(caseId);
        else counts.setInteger(caseId, current - 1);
        return true;
    }

    public static Map<String, Integer> snapshot(EntityPlayer player) {
        Map<String, Integer> out = new LinkedHashMap<>();
        NBTTagCompound counts = counts(player);
        if (counts == null) return out;
        for (Object keyValue : counts.func_150296_c()) {
            String key = (String) keyValue;
            int value = counts.getInteger(key);
            if (value > 0) out.put(key, value);
        }
        return out;
    }

    private static NBTTagCompound counts(EntityPlayer player) {
        NBTTagCompound data = PlayerData.persisted(player);
        if (!data.hasKey(ROOT, 10)) return null;
        NBTTagCompound root = data.getCompoundTag(ROOT);
        if (!root.hasKey(COUNTS, 10)) return null;
        return root.getCompoundTag(COUNTS);
    }

    private static NBTTagCompound counts(EntityPlayer player, boolean create) {
        NBTTagCompound data = PlayerData.persisted(player);
        if (!data.hasKey(ROOT, 10)) {
            if (!create) return null;
            data.setTag(ROOT, new NBTTagCompound());
        }
        NBTTagCompound root = data.getCompoundTag(ROOT);
        if (!root.hasKey(COUNTS, 10)) {
            if (!create) return null;
            root.setTag(COUNTS, new NBTTagCompound());
        }
        return root.getCompoundTag(COUNTS);
    }
}
