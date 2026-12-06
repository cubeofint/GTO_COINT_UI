package com.coint.ui.data;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagInt;
import net.minecraft.nbt.NBTTagList;

import com.coint.ui.forge.PlayerData;

/** Battle-pass progress stored in the player's persistent NBT. */
public final class BpData {

    private static final String KEY = "coint_ui_bp";
    private static final String LEVEL = "level";
    private static final String XP = "xp";
    private static final String PREMIUM = "premium";
    private static final String CLAIMED_FREE = "claimed"; // legacy bitmask, 1..63
    private static final String CLAIMED_PREM = "claimed_prem"; // legacy bitmask, 1..63
    private static final String CLAIMED_FREE_LIST = "claimed_list";
    private static final String CLAIMED_PREM_LIST = "claimed_prem_list";
    private static final String VERSION = "ver";
    private static final String FIRST_JOIN = "first_join";
    private static final int CURRENT_VERSION = 2;

    private BpData() {}

    private static NBTTagCompound root(EntityPlayer player) {
        NBTTagCompound all = PlayerData.persisted(player);
        if (!all.hasKey(KEY, 10)) {
            all.setTag(KEY, new NBTTagCompound());
        }
        NBTTagCompound t = all.getCompoundTag(KEY);
        // v2 fixes the "+100 bit" overflow bug (long shifts wrap at 64) — wipe stale masks once.
        if (t.getInteger(VERSION) < CURRENT_VERSION) {
            t.setLong(CLAIMED_FREE, 0L);
            t.setLong(CLAIMED_PREM, 0L);
            t.setInteger(VERSION, CURRENT_VERSION);
            all.setTag(KEY, t);
        }
        return t;
    }

    private static void save(EntityPlayer player, NBTTagCompound tag) {
        PlayerData.persisted(player)
            .setTag(KEY, tag);
    }

    /** Epoch millis of the first time this player ever joined the server (0 = unknown). */
    public static long getFirstJoin(EntityPlayer player) {
        return root(player).getLong(FIRST_JOIN);
    }

    /** Stamps the first join once; later calls keep the stored value. */
    public static long ensureFirstJoin(EntityPlayer player) {
        NBTTagCompound t = root(player);
        if (t.getLong(FIRST_JOIN) <= 0L) {
            t.setLong(FIRST_JOIN, System.currentTimeMillis());
            save(player, t);
        }
        return t.getLong(FIRST_JOIN);
    }

    /** Keeps the original date when a player dies and comes back as a new entity. */
    public static void copyFirstJoin(EntityPlayer from, EntityPlayer to) {
        if (from == null || to == null) return;
        long stamp = root(from).getLong(FIRST_JOIN);
        if (stamp <= 0L) return;
        NBTTagCompound t = root(to);
        if (t.getLong(FIRST_JOIN) <= 0L) {
            t.setLong(FIRST_JOIN, stamp);
            save(to, t);
        }
    }

    public static int getLevel(EntityPlayer player) {
        return Math.max(1, Math.min(maxLevel(), root(player).getInteger(LEVEL)));
    }

    /** Last level the configured reward pools pay out for. */
    public static int maxLevel() {
        return Math.max(1, RewardPools.maxTier());
    }

    public static boolean isMaxLevel(EntityPlayer player) {
        return getLevel(player) >= maxLevel();
    }

    public static void setLevel(EntityPlayer player, int level) {
        NBTTagCompound t = root(player);
        t.setInteger(LEVEL, Math.max(1, Math.min(maxLevel(), level)));
        save(player, t);
    }

    public static int getXp(EntityPlayer player) {
        if (isMaxLevel(player)) return 0; // finished pass: XP is frozen
        return Math.max(0, root(player).getInteger(XP));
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
    public static int addXp(EntityPlayer player, int amount) {
        if (amount <= 0) return 0;
        int cap = maxLevel();
        int level = getLevel(player);
        if (level >= cap) {
            // No rewards past the cap, so the XP bar simply stops filling.
            if (root(player).getInteger(XP) != 0) {
                NBTTagCompound t = root(player);
                t.setInteger(XP, 0);
                save(player, t);
            }
            return 0;
        }
        long xp = (long) getXp(player) + amount;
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
        NBTTagCompound t = root(player);
        t.setInteger(XP, (int) Math.max(0, xp));
        t.setInteger(LEVEL, Math.max(1, Math.min(cap, level)));
        save(player, t);
        return gained;
    }

    public static void setXp(EntityPlayer player, int xp) {
        NBTTagCompound t = root(player);
        int clamped = isMaxLevel(player) ? 0 : Math.min(Math.max(0, xp), xpForLevel(getLevel(player)) - 1);
        t.setInteger(XP, clamped);
        save(player, t);
    }

    public static boolean isPremium(EntityPlayer player) {
        return root(player).getBoolean(PREMIUM);
    }

    public static void setPremium(EntityPlayer player, boolean premium) {
        NBTTagCompound t = root(player);
        t.setBoolean(PREMIUM, premium);
        save(player, t);
    }

    /** Claimed tiers of one track, including the legacy long mask (tiers 1..63). */
    public static int[] getClaimedTiers(EntityPlayer player, boolean premium) {
        NBTTagCompound t = root(player);
        boolean[] seen = new boolean[BpRewards.MAX_TIER + 1];
        long mask = t.getLong(premium ? CLAIMED_PREM : CLAIMED_FREE);
        for (int tier = 1; tier <= Math.min(63, BpRewards.MAX_TIER); tier++) {
            if ((mask & (1L << tier)) != 0) seen[tier] = true;
        }
        NBTTagList list = t.getTagList(premium ? CLAIMED_PREM_LIST : CLAIMED_FREE_LIST, 3);
        for (int i = 0; i < list.tagCount(); i++) {
            int tier = Integer.parseInt(list.getStringTagAt(i));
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
    public static boolean unclaim(EntityPlayer player, int tier, boolean premium) {
        if (tier < 1 || tier > BpRewards.MAX_TIER) return false;
        NBTTagCompound t = root(player);
        boolean removed = false;

        String listKey = premium ? CLAIMED_PREM_LIST : CLAIMED_FREE_LIST;
        NBTTagList list = t.getTagList(listKey, 3);
        NBTTagList kept = new NBTTagList();
        for (int i = 0; i < list.tagCount(); i++) {
            int value = Integer.parseInt(list.getStringTagAt(i));
            if (value == tier) removed = true;
            else kept.appendTag(new NBTTagInt(value));
        }
        t.setTag(listKey, kept);

        if (tier <= 63) {
            String maskKey = premium ? CLAIMED_PREM : CLAIMED_FREE;
            long mask = t.getLong(maskKey);
            if ((mask & (1L << tier)) != 0) {
                t.setLong(maskKey, mask & ~(1L << tier));
                removed = true;
            }
        }
        save(player, t);
        return removed;
    }

    public static boolean isClaimed(EntityPlayer player, int tier, boolean premium) {
        if (tier < 1 || tier > BpRewards.MAX_TIER) return false;
        NBTTagCompound t = root(player);
        if (tier <= 63 && (t.getLong(premium ? CLAIMED_PREM : CLAIMED_FREE) & (1L << tier)) != 0) {
            return true;
        }
        NBTTagList list = t.getTagList(premium ? CLAIMED_PREM_LIST : CLAIMED_FREE_LIST, 3);
        for (int i = 0; i < list.tagCount(); i++) {
            if (Integer.parseInt(list.getStringTagAt(i)) == tier) return true;
        }
        return false;
    }

    public static void setClaimed(EntityPlayer player, int tier, boolean premium) {
        if (tier < 1 || tier > BpRewards.MAX_TIER || isClaimed(player, tier, premium)) return;
        NBTTagCompound t = root(player);
        NBTTagList list = t.getTagList(premium ? CLAIMED_PREM_LIST : CLAIMED_FREE_LIST, 3);
        list.appendTag(new NBTTagInt(tier));
        t.setTag(premium ? CLAIMED_PREM_LIST : CLAIMED_FREE_LIST, list);
        save(player, t);
    }

    public static void reset(EntityPlayer player) {
        NBTTagCompound t = root(player);
        t.setInteger(LEVEL, 1);
        t.setInteger(XP, 0);
        t.setBoolean(PREMIUM, false);
        t.setLong(CLAIMED_FREE, 0L);
        t.setLong(CLAIMED_PREM, 0L);
        t.removeTag(CLAIMED_FREE_LIST);
        t.removeTag(CLAIMED_PREM_LIST);
        save(player, t);
    }
}
