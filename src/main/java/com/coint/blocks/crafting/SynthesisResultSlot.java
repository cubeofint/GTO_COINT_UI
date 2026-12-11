package com.coint.blocks.crafting;

import net.minecraft.core.NonNullList;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.ForgeHooks;

/**
 * Vanilla result slot uses {@code RecipeType.CRAFTING} when it collects remaining items.
 * Our recipes live under {@code coint_blocks:extreme_crafting}, so the lookup is repeated
 * here with the correct type. Ingredient consumption itself is the vanilla loop.
 */
public final class SynthesisResultSlot extends ResultSlot {
    private final CraftingContainer craftSlots;
    private final Player player;

    public SynthesisResultSlot(Player player, CraftingContainer craftSlots,
                               Container resultContainer, int slotIndex, int x, int y) {
        super(player, craftSlots, resultContainer, slotIndex, x, y);
        this.craftSlots = craftSlots;
        this.player = player;
    }

    @Override
    public void onTake(Player player, ItemStack stack) {
        this.checkTakeAchievements(stack);

        ForgeHooks.setCraftingPlayer(player);
        NonNullList<ItemStack> remaining = player.level().getRecipeManager()
                .getRemainingItemsFor(CraftingRegistry.craftingType(), this.craftSlots,
                        player.level());
        ForgeHooks.setCraftingPlayer(null);

        for (int i = 0; i < remaining.size(); i++) {
            ItemStack current = this.craftSlots.getItem(i);
            ItemStack replacement = remaining.get(i);

            if (!current.isEmpty()) {
                this.craftSlots.removeItem(i, 1);
                current = this.craftSlots.getItem(i);
            }

            if (!replacement.isEmpty()) {
                if (current.isEmpty()) {
                    this.craftSlots.setItem(i, replacement);
                } else if (ItemStack.isSameItemSameTags(current, replacement)) {
                    replacement.grow(current.getCount());
                    this.craftSlots.setItem(i, replacement);
                } else if (!this.player.getInventory().add(replacement)) {
                    this.player.drop(replacement, false);
                }
            }
        }
    }
}
