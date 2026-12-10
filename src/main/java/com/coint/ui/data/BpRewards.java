package com.coint.ui.data;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** Shared battle-pass reward tables (used by both the client UI and the server claim logic). */
public final class BpRewards {
    public static final int MAX_TIER = 144;

    private static final Item[] FREE_ITEMS = {
            Items.COBBLESTONE, Items.DIRT, Items.OAK_LOG, Items.STONE_BRICKS, Items.IRON_INGOT,
            Items.COAL, Items.GRAVEL, Items.SAND, Items.OAK_PLANKS, Items.STONE_SLAB
    };
    /** Jubilee tiers 5/10/15/20/25... get a treat in the free pool. */
    private static final Item[] FREE_JUBILEE = {
            Items.DIAMOND, Items.EMERALD, Items.GOLDEN_APPLE, Items.NETHERITE_INGOT, Items.DIAMOND_BLOCK
    };
    /** Premium track: vanilla "tasty" loot from the start. */
    private static final Item[] PREM_ITEMS = {
            Items.DIAMOND_BLOCK, Items.NETHERITE_INGOT, Items.EMERALD_BLOCK, Items.GOLDEN_APPLE,
            Items.ENCHANTED_GOLDEN_APPLE, Items.NETHERITE_BLOCK, Items.DIAMOND, Items.ENDER_PEARL,
            Items.BEACON, Items.ELYTRA
    };
    private static final int[] AMOUNTS = {1, 256, 1, 4, 64, 64, 128, 32, 64, 1};

    private BpRewards() {}

    public static boolean isJubilee(int tier) {
        return tier > 0 && tier % 5 == 0;
    }

    public static Item free(int tier) {
        int idx = (tier - 1) % FREE_ITEMS.length;
        return isJubilee(tier)
                ? FREE_JUBILEE[(tier / 5 - 1) % FREE_JUBILEE.length]
                : FREE_ITEMS[idx];
    }

    public static Item premium(int tier) {
        return PREM_ITEMS[(tier - 1) % PREM_ITEMS.length];
    }

    public static int count(int tier) {
        return isJubilee(tier) ? 1 : AMOUNTS[(tier - 1) % AMOUNTS.length];
    }
}
