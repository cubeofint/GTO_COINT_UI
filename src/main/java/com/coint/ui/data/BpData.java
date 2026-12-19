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
    private static final String SEASON = "season";
    private static final String WEEK_KEY = "week";
    private static final String WEEK_XP = "week_xp";
    private static final String DAY_KEY = "day";
    private static final String CONTRACT_XP = "contract_xp";
    private static final String PASSIVE_XP = "passive_xp";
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
        // New season: wipe progress and claims, keep the first-join stamp.
        if (!SEASON_ID.equals(t.getString(SEASON))) {
            t.putString(SEASON, SEASON_ID);
            t.putInt(LEVEL, 1);
            t.putInt(XP, 0);
            t.putLong(CLAIMED_FREE, 0L);
            t.putLong(CLAIMED_PREM, 0L);
            t.remove(CLAIMED_FREE_LIST);
            t.remove(CLAIMED_PREM_LIST);
            t.putInt(WEEK_XP, 0);
            t.putInt(CONTRACT_XP, 0);
            t.putInt(PASSIVE_XP, 0);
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
        notifyMetrics(player);
    }

    public static int getXp(Player player) {
        if (isMaxLevel(player)) return 0;   // finished pass: XP is frozen
        return Math.max(0, root(player).getInt(XP));
    }

    /**
     * Season 18.12.2026 - 28.02.2027 (62 days), 75 levels. XP curve:
     * min(12 000, 650 + 0.296 * L^2); full pass = 88 895 XP (same total budget as the
     * 100/50-level curves, stretched over 75 rewards: active ~day 46, very active ~day 38,
     * casual reaches ~L68 by day 62). Guardrails still keep an over-active player from
     * finishing in a week.
     */
    public static final String SEASON_ID = "2026-12";
    public static final int TOTAL_XP = 88_895;
    public static final int XP_BASE = 650;
    public static final double XP_GROWTH = 0.296;
    public static final int XP_SOFT_CAP = 12_000;
    public static final int WEEKLY_XP_SOFT_CAP = 9_000;
    public static final double WEEKLY_CAP_TAIL = 0.25;
    public static final int CONTRACT_DAY_SOFT_CAP = 800;
    public static final double CONTRACT_TAIL = 0.15;
    public static final int PASSIVE_DAY_CAP = 480;
    private static final java.time.LocalDate SEASON_START = java.time.LocalDate.of(2026, 12, 18);
    private static final int SEASON_DAYS = 62;
    /** Daily and weekly XP guardrails roll over at 00:00 MSK (Europe/Moscow), like quests. */
    private static final java.time.ZoneId MSK = java.time.ZoneId.of("Europe/Moscow");

    private static java.time.LocalDate todayMsk() {
        return java.time.LocalDate.now(MSK);
    }

    /** Where the XP came from: passive time, quests, contracts or one-off achievements. */
    public enum Source { QUEST, CONTRACT, PASSIVE, ACHIEVEMENT, GENERIC }

    public static int xpForLevel(int level) {
        int l = Math.max(1, level);
        return Math.min(XP_SOFT_CAP, (int) Math.round(XP_BASE + XP_GROWTH * l * l));
    }

    /** Total XP needed to stand on {@code level} (sum of the costs of the previous levels). */
    public static int xpAtLevel(int level) {
        int total = 0;
        for (int l = 1; l < Math.max(1, level); l++) total += xpForLevel(l);
        return total;
    }

    public static int addXp(Player player, int amount) {
        return addXp(player, amount, Source.GENERIC);
    }

    /**
     * Adds XP, rolling over into levels, applying the season guardrails:
     * passive daily cap, contract daily soft cap, weekly soft cap and a small catch-up bonus.
     */
    public static int addXp(Player player, int amount, Source source) {
        if (amount <= 0) return 0;
        int cap = maxLevel();
        int level = getLevel(player);
        if (level >= cap) {
            if (root(player).getInt(XP) != 0) {
                CompoundTag t = root(player);
                t.putInt(XP, 0);
                save(player, t);
            }
            return 0;
        }

        CompoundTag tag = root(player);
        java.time.LocalDate today = todayMsk();
        String day = today.toString();
        String week = today.getYear() + "-" + today.get(java.time.temporal.WeekFields.ISO.weekOfWeekBasedYear());
        if (!day.equals(tag.getString(DAY_KEY))) {
            tag.putString(DAY_KEY, day);
            tag.putInt(CONTRACT_XP, 0);
            tag.putInt(PASSIVE_XP, 0);
        }
        if (!week.equals(tag.getString(WEEK_KEY))) {
            tag.putString(WEEK_KEY, week);
            tag.putInt(WEEK_XP, 0);
        }

        int effective = amount;
        if (source == Source.PASSIVE) {
            int used = tag.getInt(PASSIVE_XP);
            effective = Math.max(0, Math.min(effective, PASSIVE_DAY_CAP - used));
            tag.putInt(PASSIVE_XP, used + effective);
        }

        if (source == Source.CONTRACT) {
            int used = tag.getInt(CONTRACT_XP);
            if (used >= CONTRACT_DAY_SOFT_CAP) {
                effective = (int) Math.floor(effective * CONTRACT_TAIL);
            } else if (used + amount > CONTRACT_DAY_SOFT_CAP) {
                int full = CONTRACT_DAY_SOFT_CAP - used;
                effective = full + (int) Math.floor((amount - full) * CONTRACT_TAIL);
            }
            tag.putInt(CONTRACT_XP, used + amount);
        }

        if (source == Source.QUEST || source == Source.CONTRACT) {
            // catch-up: falling behind the expected pace grants a small bonus
            int dayIndex = (int) Math.max(1,
                    Math.min(SEASON_DAYS, java.time.temporal.ChronoUnit.DAYS.between(SEASON_START, today) + 1));
            double expected = TOTAL_XP * (dayIndex / (double) SEASON_DAYS);
            double actual = xpAtLevel(level) + getXp(player);
            double share = expected <= 0 ? 1 : actual / expected;
            if (share < 0.75) effective = (int) Math.round(effective * 1.25);
            else if (share < 0.90) effective = (int) Math.round(effective * 1.15);

            int used = tag.getInt(WEEK_XP);
            if (used >= WEEKLY_XP_SOFT_CAP) {
                effective = (int) Math.floor(effective * WEEKLY_CAP_TAIL);
            } else if (used + amount > WEEKLY_XP_SOFT_CAP) {
                int full = WEEKLY_XP_SOFT_CAP - used;
                effective = full + (int) Math.floor((effective - full) * WEEKLY_CAP_TAIL);
            }
            tag.putInt(WEEK_XP, used + amount);
        }

        if (effective <= 0) {
            save(player, tag);
            return 0;
        }

        int xp = getXp(player) + effective;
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
        tag.putInt(XP, Math.max(0, xp));
        tag.putInt(LEVEL, Math.max(1, Math.min(cap, level)));
        save(player, tag);
        notifyMetrics(player);
        return gained;
    }

    public static void setXp(Player player, int xp) {
        CompoundTag t = root(player);
        int clamped = isMaxLevel(player) ? 0
                : Math.min(Math.max(0, xp), xpForLevel(getLevel(player)) - 1);
        t.putInt(XP, clamped);
        save(player, t);
        notifyMetrics(player);
    }

    /** Passive (hourly) XP earned today, 0 after the daily rollover. */
    public static int passiveXpToday(Player player) {
        CompoundTag t = root(player);
        String day = todayMsk().toString();
        return day.equals(t.getString(DAY_KEY)) ? t.getInt(PASSIVE_XP) : 0;
    }

    /** Quest/contract XP earned this ISO week, 0 after the weekly rollover. */
    public static int weekXp(Player player) {
        CompoundTag t = root(player);
        java.time.LocalDate today = todayMsk();
        String week = today.getYear() + "-"
                + today.get(java.time.temporal.WeekFields.ISO.weekOfWeekBasedYear());
        return week.equals(t.getString(WEEK_KEY)) ? t.getInt(WEEK_XP) : 0;
    }

    public static boolean isPremium(Player player) {
        return root(player).getBoolean(PREMIUM);
    }

    public static void setPremium(Player player, boolean premium) {
        boolean was = isPremium(player);
        CompoundTag t = root(player);
        t.putBoolean(PREMIUM, premium);
        save(player, t);
        if (premium && !was && player instanceof net.minecraft.server.level.ServerPlayer online) {
            com.coint.ui.metrics.MetricsData.premiumBought(online);
        }
        notifyMetrics(player);
    }

    private static void notifyMetrics(Player player) {
        if (player instanceof net.minecraft.server.level.ServerPlayer online) {
            com.coint.ui.metrics.MetricsData.bpChanged(online);
        }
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
        t.putInt(WEEK_XP, 0);
        t.putInt(CONTRACT_XP, 0);
        t.putInt(PASSIVE_XP, 0);
        save(player, t);
    }
}
