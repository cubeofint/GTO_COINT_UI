package com.coint.ui.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;

/** Battle-pass progress stored in the player's persistent NBT. */
public final class BpData {
    private static final String KEY = "coint_ui_bp";
    private static final String LEVEL = "level";
    private static final String XP = "xp";
    private static final String PREMIUM = "premium";
    private static final String CLAIMED_FREE = "claimed";       // legacy bitmask, 1..63
    private static final String CLAIMED_PREM = "claimed_prem";  // legacy bitmask, 1..63
    private static final String CLAIMED_FREE_LIST = "claimed_list";
    private static final String CLAIMED_PREM_LIST = "claimed_prem_list";
    private static final String VERSION = "ver";
    private static final String FIRST_JOIN = "first_join";
    private static final int CURRENT_VERSION = 2;

    private BpData() {}

    private static CompoundTag root(Player player) {
        CompoundTag all = player.getPersistentData();
        if (!all.contains(KEY, Tag.TAG_COMPOUND)) {
            all.put(KEY, new CompoundTag());
        }
        CompoundTag t = all.getCompound(KEY);
        // v2 fixes the "+100 bit" overflow bug (long shifts wrap at 64) — wipe stale masks once.
        if (t.getInt(VERSION) < CURRENT_VERSION) {
            t.putLong(CLAIMED_FREE, 0L);
            t.putLong(CLAIMED_PREM, 0L);
            t.putInt(VERSION, CURRENT_VERSION);
            all.put(KEY, t);
        }
        return t;
    }

    private static void save(Player player, CompoundTag tag) {
        player.getPersistentData().put(KEY, tag);
    }

    /** Epoch millis of the first time this player ever joined the server (0 = unknown). */
    public static long getFirstJoin(Player player) {
        return root(player).getLong(FIRST_JOIN);
    }

    /** Stamps the first join once; later calls keep the stored value. */
    public static long ensureFirstJoin(Player player) {
        CompoundTag t = root(player);
        if (t.getLong(FIRST_JOIN) <= 0L) {
            t.putLong(FIRST_JOIN, System.currentTimeMillis());
            save(player, t);
        }
        return t.getLong(FIRST_JOIN);
    }

    /** Keeps the original date when a player dies and comes back as a new entity. */
    public static void copyFirstJoin(Player from, Player to) {
        if (from == null || to == null) return;
        long stamp = root(from).getLong(FIRST_JOIN);
        if (stamp <= 0L) return;
        CompoundTag t = root(to);
        if (t.getLong(FIRST_JOIN) <= 0L) {
            t.putLong(FIRST_JOIN, stamp);
            save(to, t);
        }
    }

    public static int getLevel(Player player) {        return Math.max(1, Math.min(maxLevel(), root(player).getInt(LEVEL)));
    }

    /** Last level the configured reward pools pay out for. */
    public static int maxLevel() {
        return Math.max(1, RewardPools.maxTier());
    }

    public static boolean isMaxLevel(Player player) {
        return getLevel(player) >= maxLevel();
    }

    public static void setLevel(Player player, int level) {
        CompoundTag t = root(player);
        t.putInt(LEVEL, Math.max(1, Math.min(maxLevel(), level)));
        save(player, t);
    }

    public static int getXp(Player player) {
        if (isMaxLevel(player)) return 0;   // finished pass: XP is frozen
        return Math.max(0, root(player).getInt(XP));
    }

    /** Level N requires N * XP_STEP XP: 1 -> 250, 2 -> 500, 3 -> 750 ... */
    public static final int XP_STEP = 250;

    public static int xpForLevel(int level) {
        return Math.max(1, level) * XP_STEP;
    }

    /**
     * Adds XP, rolling over into levels.
     *
     * @return how many levels were gained (0 if none)
     */
    public static int addXp(Player player, int amount) {
        if (amount <= 0) return 0;
        int cap = maxLevel();
        int level = getLevel(player);
        if (level >= cap) {
            // No rewards past the cap, so the XP bar simply stops filling.
            if (root(player).getInt(XP) != 0) {
                CompoundTag t = root(player);
                t.putInt(XP, 0);
                save(player, t);
            }
            return 0;
        }
        int xp = getXp(player) + amount;
        int gained = 0;
        while (level < cap && xp >= xpForLevel(level)) {
            xp -= xpForLevel(level);
            level++;
            gained++;
        }
        if (level >= cap) {
            level = cap;
            xp = 0;
        }
        CompoundTag t = root(player);
        t.putInt(XP, Math.max(0, xp));
        t.putInt(LEVEL, Math.max(1, Math.min(cap, level)));
        save(player, t);
        return gained;
    }

    public static void setXp(Player player, int xp) {
        CompoundTag t = root(player);
        int clamped = isMaxLevel(player) ? 0
                : Math.min(Math.max(0, xp), xpForLevel(getLevel(player)) - 1);
        t.putInt(XP, clamped);
        save(player, t);
    }

    public static boolean isPremium(Player player) {
        return root(player).getBoolean(PREMIUM);
    }

    public static void setPremium(Player player, boolean premium) {
        CompoundTag t = root(player);
        t.putBoolean(PREMIUM, premium);
        save(player, t);
    }

    /** Claimed tiers of one track, including the legacy long mask (tiers 1..63). */
    public static int[] getClaimedTiers(Player player, boolean premium) {
        CompoundTag t = root(player);
        boolean[] seen = new boolean[BpRewards.MAX_TIER + 1];
        long mask = t.getLong(premium ? CLAIMED_PREM : CLAIMED_FREE);
        for (int tier = 1; tier <= Math.min(63, BpRewards.MAX_TIER); tier++) {
            if ((mask & (1L << tier)) != 0) seen[tier] = true;
        }
        ListTag list = t.getList(premium ? CLAIMED_PREM_LIST : CLAIMED_FREE_LIST, Tag.TAG_INT);
        for (int i = 0; i < list.size(); i++) {
            int tier = list.getInt(i);
            if (tier >= 1 && tier <= BpRewards.MAX_TIER) seen[tier] = true;
        }
        List<Integer> out = new ArrayList<>();
        for (int tier = 1; tier <= BpRewards.MAX_TIER; tier++) {
            if (seen[tier]) out.add(tier);
        }
        int[] arr = new int[out.size()];
        for (int i = 0; i < arr.length; i++) arr[i] = out.get(i);
        return arr;
    }

    /** Clears the "claimed" flag of one tier so the player can claim it again from the menu. */
    public static boolean unclaim(Player player, int tier, boolean premium) {
        if (tier < 1 || tier > BpRewards.MAX_TIER) return false;
        CompoundTag t = root(player);
        boolean removed = false;

        String listKey = premium ? CLAIMED_PREM_LIST : CLAIMED_FREE_LIST;
        ListTag list = t.getList(listKey, Tag.TAG_INT);
        ListTag kept = new ListTag();
        for (int i = 0; i < list.size(); i++) {
            int value = list.getInt(i);
            if (value == tier) removed = true;
            else kept.add(IntTag.valueOf(value));
        }
        t.put(listKey, kept);

        if (tier <= 63) {
            String maskKey = premium ? CLAIMED_PREM : CLAIMED_FREE;
            long mask = t.getLong(maskKey);
            if ((mask & (1L << tier)) != 0) {
                t.putLong(maskKey, mask & ~(1L << tier));
                removed = true;
            }
        }
        save(player, t);
        return removed;
    }

    public static boolean isClaimed(Player player, int tier, boolean premium) {
        if (tier < 1 || tier > BpRewards.MAX_TIER) return false;
        CompoundTag t = root(player);
        if (tier <= 63
                && (t.getLong(premium ? CLAIMED_PREM : CLAIMED_FREE) & (1L << tier)) != 0) {
            return true;
        }
        ListTag list = t.getList(premium ? CLAIMED_PREM_LIST : CLAIMED_FREE_LIST, Tag.TAG_INT);
        for (int i = 0; i < list.size(); i++) {
            if (list.getInt(i) == tier) return true;
        }
        return false;
    }

    public static void setClaimed(Player player, int tier, boolean premium) {
        if (tier < 1 || tier > BpRewards.MAX_TIER || isClaimed(player, tier, premium)) return;
        CompoundTag t = root(player);
        ListTag list = t.getList(premium ? CLAIMED_PREM_LIST : CLAIMED_FREE_LIST, Tag.TAG_INT);
        list.add(IntTag.valueOf(tier));
        t.put(premium ? CLAIMED_PREM_LIST : CLAIMED_FREE_LIST, list);
        save(player, t);
    }

    public static void reset(Player player) {
        CompoundTag t = root(player);
        t.putInt(LEVEL, 1);
        t.putInt(XP, 0);
        t.putBoolean(PREMIUM, false);
        t.putLong(CLAIMED_FREE, 0L);
        t.putLong(CLAIMED_PREM, 0L);
        t.remove(CLAIMED_FREE_LIST);
        t.remove(CLAIMED_PREM_LIST);
        save(player, t);
    }
}
