package com.coint.cosmetics.client;

import com.coint.cosmetics.api.CosmeticCategory;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Client side copy of what every player is wearing. Populated by {@code S2CSyncCosmeticPacket}.
 */
public final class ClientCosmeticCache {
    private static final Map<UUID, Map<CosmeticCategory, ItemStack>> WORN = new HashMap<>();

    private ClientCosmeticCache() {
    }

    /** All worn cosmetics of a player, keyed by category. */
    public static Map<CosmeticCategory, ItemStack> getAll(UUID playerId) {
        return WORN.getOrDefault(playerId, Map.of());
    }

    public static ItemStack get(UUID playerId, CosmeticCategory category) {
        return getAll(playerId).getOrDefault(category, ItemStack.EMPTY);
    }

    public static void set(UUID playerId, Map<CosmeticCategory, ItemStack> worn) {
        if (worn.isEmpty()) {
            WORN.remove(playerId);
        } else {
            WORN.put(playerId, worn);
        }
    }

    public static void clear() {
        WORN.clear();
    }
}
