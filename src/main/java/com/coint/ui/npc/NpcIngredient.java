package com.coint.ui.npc;

import net.minecraft.world.item.ItemStack;

/**
 * One line of a contract as shown in the UI.
 *
 * <p>{@code fluidId} is empty for item contracts. Fluid contracts are measured in mB and can be
 * paid with any container item that holds the fluid (small cell, large cell, universal cell,
 * drum or any other {@code IFluidHandlerItem}).</p>
 *
 * <p>{@code stack} carries the exact item with NBT for admin-defined contracts; it is empty for
 * built-in item lines that match by item id only.</p>
 */
public record NpcIngredient(String itemId, String fluidId, int need, int have, ItemStack stack) {

    public boolean fluid() {
        return fluidId != null && !fluidId.isBlank();
    }

    public boolean satisfied() {
        return have >= need;
    }
}
