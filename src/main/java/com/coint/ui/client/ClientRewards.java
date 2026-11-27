package com.coint.ui.client;

import com.coint.ui.data.BpReward;
import com.coint.ui.data.RewardPools;

/** Client-side mirror of the reward pools (filled by BpNetwork.RewardsPacket). */
public final class ClientRewards {
    private static final BpReward[] FREE = empty();
    private static final BpReward[] PREM = empty();
    private static boolean configured = false;
    private static final java.util.List<Runnable> LISTENERS =
            new java.util.concurrent.CopyOnWriteArrayList<>();

    private ClientRewards() {}

    private static BpReward[] empty() {
        BpReward[] a = new BpReward[RewardPools.SIZE];
        for (int i = 0; i < a.length; i++) a[i] = BpReward.empty();
        return a;
    }

    public static void update(BpReward[] free, BpReward[] prem, boolean configured) {
        for (int i = 0; i < RewardPools.SIZE; i++) {
            FREE[i] = (free != null && i < free.length && free[i] != null) ? free[i] : BpReward.empty();
            PREM[i] = (prem != null && i < prem.length && prem[i] != null) ? prem[i] : BpReward.empty();
        }
        ClientRewards.configured = configured;
        for (Runnable listener : LISTENERS) listener.run();
    }

    public static void addListener(Runnable listener) { LISTENERS.add(listener); }

    public static void removeListener(Runnable listener) { LISTENERS.remove(listener); }

    public static boolean isConfigured() { return configured; }

    public static BpReward get(int tier, boolean premium) {
        if (tier < 1 || tier > RewardPools.SIZE) return BpReward.empty();
        return premium ? PREM[tier - 1] : FREE[tier - 1];
    }

    /**
     * How many tiers the pool actually defines. The menu only draws this many slots, so a
     * 100-entry crate does not create 44 empty placeholder cards.
     */
    public static int maxTier() {
        if (!configured) return 50;   // untouched pools keep the old default pass length
        int max = 0;
        for (int i = 0; i < RewardPools.SIZE; i++) {
            if (!FREE[i].isEmpty() || !PREM[i].isEmpty()) max = i + 1;
        }
        return Math.max(1, max);
    }
}
