package com.coint.ui.client;

import com.coint.ui.data.BpRewards;

/** Client-side mirror of the player's battle-pass progress (filled by BpNetwork.SyncPacket). */
public final class ClientBpCache {
    private static int level = 1;
    /** Last raw level from the server; may exceed the current season cap. */
    private static int rawLevel = 1;
    private static int xp = 0;
    private static boolean premium = false;
    private static int passiveXp, passiveCap = 480, weekXp, weekCap = 22000;
    private static boolean[] claimedFree = new boolean[BpRewards.MAX_TIER + 1];
    private static boolean[] claimedPrem = new boolean[BpRewards.MAX_TIER + 1];
    private static final java.util.List<Runnable> LISTENERS =
            new java.util.concurrent.CopyOnWriteArrayList<>();

    private ClientBpCache() {}

    public static void update(int level, int xp, boolean premium,
                              int[] claimedFree, int[] claimedPrem) {
        update(level, xp, premium, claimedFree, claimedPrem, 0, 480, 0, 22000);
    }

    public static void update(int level, int xp, boolean premium,
                              int[] claimedFree, int[] claimedPrem,
                              int passiveXp, int passiveCap, int weekXp, int weekCap) {
        int previousRaw = rawLevel;
        int previousDisplayed = ClientBpCache.level;
        int cap = Math.max(1, ClientRewards.maxTier());
        rawLevel = Math.max(1, level);
        int clamped = Math.min(cap, rawLevel);
        ClientBpCache.level = clamped;
        ClientBpCache.xp = Math.max(0, xp);
        ClientBpCache.premium = premium;
        ClientBpCache.claimedFree = toArray(claimedFree);
        ClientBpCache.claimedPrem = toArray(claimedPrem);
        ClientBpCache.passiveXp = Math.max(0, passiveXp);
        ClientBpCache.passiveCap = Math.max(1, passiveCap);
        ClientBpCache.weekXp = Math.max(0, weekXp);
        ClientBpCache.weekCap = Math.max(1, weekCap);
        // Only a real level gain pops the toast. A cap change (e.g. a new 50-level pass) may reveal
        // a higher stored level, but that is not a level-up and must stay silent.
        if (rawLevel > previousRaw && clamped > previousDisplayed) {
            HudToasts.push(LevelUpToast.DURATION, () -> LevelUpToast.show(clamped));
        }
        for (Runnable listener : LISTENERS) {
            listener.run();
        }
    }

    private static boolean[] toArray(int[] tiers) {
        boolean[] out = new boolean[BpRewards.MAX_TIER + 1];
        if (tiers != null) {
            for (int tier : tiers) {
                if (tier >= 1 && tier <= BpRewards.MAX_TIER) out[tier] = true;
            }
        }
        return out;
    }

    public static void addListener(Runnable listener) { LISTENERS.add(listener); }
    public static void removeListener(Runnable listener) { LISTENERS.remove(listener); }

    public static int getLevel() { return level; }
    public static int getPassiveXp() { return passiveXp; }
    public static int getPassiveCap() { return passiveCap; }
    public static int getWeekXp() { return weekXp; }
    public static int getWeekCap() { return weekCap; }
    public static int getXp() { return xp; }
    public static boolean isPremium() { return premium; }

    public static boolean isClaimed(int tier, boolean premium) {
        if (tier < 1 || tier > BpRewards.MAX_TIER) return false;
        return premium ? claimedPrem[tier] : claimedFree[tier];
    }

    /** Number of claimed tiers; used as a cheap change signature by the BP view. */
    public static int claimedCount(boolean premium) {
        boolean[] src = premium ? claimedPrem : claimedFree;
        int count = 0;
        for (int i = 1; i < src.length; i++) if (src[i]) count++;
        return count;
    }
}
