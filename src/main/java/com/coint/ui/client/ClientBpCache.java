package com.coint.ui.client;

import com.coint.ui.data.BpRewards;

/** Client-side mirror of the player's battle-pass progress (filled by BpNetwork.SyncPacket). */
public final class ClientBpCache {
    private static int level = 1;
    private static int xp = 0;
    private static boolean premium = false;
    private static boolean[] claimedFree = new boolean[BpRewards.MAX_TIER + 1];
    private static boolean[] claimedPrem = new boolean[BpRewards.MAX_TIER + 1];
    private static final java.util.List<Runnable> LISTENERS =
            new java.util.concurrent.CopyOnWriteArrayList<>();

    private ClientBpCache() {}

    public static void update(int level, int xp, boolean premium,
                              int[] claimedFree, int[] claimedPrem) {
        int previousLevel = ClientBpCache.level;
        int cap = Math.max(1, ClientRewards.maxTier());
        ClientBpCache.level = Math.max(1, Math.min(cap, level));
        ClientBpCache.xp = Math.max(0, xp);
        ClientBpCache.premium = premium;
        ClientBpCache.claimedFree = toArray(claimedFree);
        ClientBpCache.claimedPrem = toArray(claimedPrem);
        if (level > previousLevel) {
            HudToasts.push(LevelUpToast.DURATION, () -> LevelUpToast.show(level));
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
