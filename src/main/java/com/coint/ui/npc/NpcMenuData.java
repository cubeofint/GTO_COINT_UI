package com.coint.ui.npc;

import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Server snapshot of one NPC's daily board. */
public record NpcMenuData(String npcId, String tierName, int tierIndex, int picksLeft,
                          int picksTotal, List<Entry> entries) {

    /**
     * One of the five slots. Hidden slots carry no kind/ingredients; revealed slots are the random
     * contract the player opened today.
     *
     * <p>{@code title}/{@code description} are non-empty only for admin-defined contracts; built-in
     * cards keep using the localization key derived from {@code kind}.</p>
     */
    public record Entry(int slot, String kind, List<NpcIngredient> ingredients,
                        boolean revealed, boolean done, boolean tierOk, String tier,
                        int rewardXp, int rewardG, String title, String description,
                        List<ItemStack> rewardItems) {
    }
}
