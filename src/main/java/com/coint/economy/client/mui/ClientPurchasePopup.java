package com.coint.economy.client.mui;

import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Last successful purchase, shown as an in-terminal popup instead of a HUD toast. */
public final class ClientPurchasePopup {
    public record Purchase(ItemStack item, int amount, long totalPrice, boolean sale, long at) {}

    private static final List<Runnable> LISTENERS = new ArrayList<>();
    private static Purchase current;

    private ClientPurchasePopup() {
    }

    public static void set(Purchase purchase) {
        current = purchase;
        for (Runnable listener : List.copyOf(LISTENERS)) {
            listener.run();
        }
    }

    public static Purchase get() {
        return current;
    }

    public static void addListener(Runnable listener) {
        if (listener != null && !LISTENERS.contains(listener)) {
            LISTENERS.add(listener);
        }
    }

    public static void removeListener(Runnable listener) {
        LISTENERS.remove(listener);
    }
}
