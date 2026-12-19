package com.coint.economy.trade;

import com.coint.ui.leaderboard.FTBTeamsBridge;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

import java.util.UUID;

/**
 * Team-aware console lookups: one trading terminal per FTB team.
 *
 * <p>FTB Teams gives every player an effective team (a personal team while solo, the party team
 * after joining one). Console ownership is still stored on the placer's UUID, but every member of
 * that team counts as the console's user: they can edit it, trade through it, and none of them
 * may place a second controller.</p>
 */
public final class ConsoleAccess {
    private ConsoleAccess() {}

    public static boolean sameTeam(UUID a, UUID b) {
        return FTBTeamsBridge.sameTeam(a, b);
    }

    /** Console entry owned by the player or by a member of their FTB team, or {@code null}. */
    public static ConsoleRegistry.Entry entryFor(MinecraftServer server, UUID player) {
        if (server == null || player == null) {
            return null;
        }
        ConsoleRegistry registry = ConsoleRegistry.get(server.overworld());
        ConsoleRegistry.Entry own = registry.consoleOf(player);
        if (own != null) {
            return own;
        }
        for (ConsoleRegistry.Entry entry : registry.all()) {
            if (entry != null && entry.owner() != null
                    && FTBTeamsBridge.sameTeam(entry.owner(), player)) {
                return entry;
            }
        }
        return null;
    }

    /**
     * True while any console of the player's FTB team still exists (stale records of that team
     * are unregistered on the way).
     */
    public static boolean hasConsole(MinecraftServer server, UUID player) {
        if (server == null || player == null) {
            return false;
        }
        ConsoleRegistry registry = ConsoleRegistry.get(server.overworld());
        for (ConsoleRegistry.Entry entry : registry.all()) {
            if (entry == null || entry.owner() == null) {
                continue;
            }
            if (!entry.owner().equals(player)
                    && !FTBTeamsBridge.sameTeam(entry.owner(), player)) {
                continue;
            }
            ServerLevel level = server.getLevel(ResourceKey.create(
                    Registries.DIMENSION, entry.dimension()));
            if (level == null) {
                continue;
            }
            if (!level.hasChunkAt(entry.pos())) {
                return true;   // cannot verify, assume it still stands
            }
            if (level.getBlockEntity(entry.pos()) instanceof ExchangerBlockEntity) {
                return true;
            }
            registry.unregister(entry.owner(), entry.pos());
        }
        return false;
    }
}
