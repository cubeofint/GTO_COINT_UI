package com.coint.economy.trade;

import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tiny per-player packet throttle.
 *
 * <p>The terminal is chatty by design (catalog refresh, picker paging, price edits). A malicious
 * client can otherwise re-send those packets every tick and force full catalog rebuilds with AE
 * simulations. Every C2S handler calls {@link #allow} first; the cooldown is per action so a fast
 * picker search does not block a purchase.</p>
 */
public final class PacketGuard {
    private static final Map<String, Long> LAST = new ConcurrentHashMap<>();

    private PacketGuard() {
    }

    public static boolean allow(ServerPlayer player, String action, long millis) {
        if (player == null) {
            return false;
        }
        UUID id = player.getUUID();
        if (id == null) {
            return false;
        }
        String key = id + ":" + action;
        long now = System.currentTimeMillis();
        Long previous = LAST.get(key);
        if (previous != null && now - previous < millis) {
            return false;
        }
        LAST.put(key, now);
        if (LAST.size() > 4096) {
            // keep the map bounded on long uptimes / many players
            LAST.entrySet().removeIf(e -> now - e.getValue() > 60_000L);
        }
        return true;
    }
}
