package com.coint.ui.data;

import com.coint.ui.forge.LegacyItems;

/** Vanilla defaults until an admin configures season rewards. */
public final class BpRewards {

    public static final int MAX_TIER = 144;
    private static final String[] FREE = { "cobblestone", "dirt", "log", "stonebrick", "iron_ingot", "coal", "gravel",
        "sand", "planks", "stone_slab" };
    private static final String[] JUBILEE = { "diamond", "emerald", "golden_apple", "gold_ingot", "diamond_block" };
    private static final String[] PREMIUM = { "diamond_block", "gold_block", "emerald_block", "golden_apple",
        "golden_apple@1", "iron_block", "diamond", "ender_pearl", "beacon", "nether_star" };
    private static final int[] QUANTITIES = { 1, 256, 1, 4, 64, 64, 128, 32, 64, 1 };

    private BpRewards() {}

    public static boolean isJubilee(int tier) {
        return tier > 0 && tier % 5 == 0;
    }

    public static BpReward reward(int tier, boolean premium) {
        if (tier < 1 || tier > MAX_TIER) return BpReward.empty();
        int index = (tier - 1) % FREE.length;
        String item = premium ? PREMIUM[index]
            : isJubilee(tier) ? JUBILEE[(tier / 5 - 1) % JUBILEE.length] : FREE[index];
        return BpReward.item(LegacyItems.resolve("minecraft:" + item, isJubilee(tier) ? 1 : QUANTITIES[index]));
    }
}
