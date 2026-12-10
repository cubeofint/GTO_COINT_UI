package com.coint.economy.trade;

import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Set;

/**
 * Items that must never become market lots.
 *
 * <p>Virtual item providers (e.g. {@code gtmthings:virtual_item_provider}) are infinite
 * abstractions: listing them would let a buyer pull arbitrary items through the ME→ME transfer,
 * and their stack size is meaningless. They are hidden from the picker and rejected server-side.</p>
 */
public final class TradeRules {
    private TradeRules() {
    }

    public static boolean isBlocked(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        var id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (id == null) {
            return false;
        }
        String key = id.toString().toLowerCase(java.util.Locale.ROOT);
        return key.contains("virtual_item_provider")
                || key.contains("virtual_fluid_provider")
                || key.startsWith("gtmthings:virtual_");
    }
}
