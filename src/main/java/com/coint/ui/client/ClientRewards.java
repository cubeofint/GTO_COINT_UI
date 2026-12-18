package com.coint.ui.client;

import com.coint.ui.data.BpReward;
import com.coint.ui.data.RewardPools;

/** Client-side mirror of the reward pools (filled by BpNetwork.RewardsPacket). */
public final class ClientRewards {
    private static final BpReward[] FREE = empty();
    private static final BpReward[] PREM = empty();
    private static boolean configured = false;
    private static volatile int revision;
    private static java.time.LocalDateTime seasonStart = RewardPools.DEFAULT_SEASON_START;
    private static java.time.LocalDateTime seasonEnd = RewardPools.DEFAULT_SEASON_END;
    private static final java.util.List<Runnable> LISTENERS =
            new java.util.concurrent.CopyOnWriteArrayList<>();

    private ClientRewards() {}

    private static BpReward[] empty() {
        BpReward[] a = new BpReward[RewardPools.SIZE];
        for (int i = 0; i < a.length; i++) a[i] = BpReward.empty();
        return a;
    }

    public static void update(BpReward[] free, BpReward[] prem, boolean configured) {
        update(free, prem, configured, null, null);
    }

    public static void update(BpReward[] free, BpReward[] prem, boolean configured,
                              String startIso, String endIso) {
        for (int i = 0; i < RewardPools.SIZE; i++) {
            FREE[i] = (free != null && i < free.length && free[i] != null) ? free[i] : BpReward.empty();
            PREM[i] = (prem != null && i < prem.length && prem[i] != null) ? prem[i] : BpReward.empty();
        }
        ClientRewards.configured = configured;
        seasonStart = RewardPools.parseSeason(startIso, RewardPools.DEFAULT_SEASON_START);
        seasonEnd = RewardPools.parseSeason(endIso, RewardPools.DEFAULT_SEASON_END);
        revision++;
        for (Runnable listener : LISTENERS) listener.run();
    }

    /** Bumped whenever the reward pool changes, so detached/pre-warmed views can refresh. */
    public static int revision() { return revision; }

    public static java.time.LocalDateTime seasonStart() { return seasonStart; }
    public static java.time.LocalDateTime seasonEnd() { return seasonEnd; }

    public static void addListener(Runnable listener) { LISTENERS.add(listener); }

    public static void removeListener(Runnable listener) { LISTENERS.remove(listener); }

    public static boolean isConfigured() { return configured; }

    public static BpReward get(int tier, boolean premium) {
        if (tier < 1 || tier > RewardPools.SIZE) return BpReward.empty();
        return premium ? PREM[tier - 1] : FREE[tier - 1];
    }

    /** Fixed season length (1..75); empty reward slots are still drawn as empty cards. */
    public static int maxTier() {
        return RewardPools.SEASON_LEVELS;
    }
}
