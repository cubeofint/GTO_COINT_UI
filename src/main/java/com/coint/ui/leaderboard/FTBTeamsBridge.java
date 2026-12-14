package com.coint.ui.leaderboard;

import java.lang.reflect.Method;
import java.util.Optional;
import java.util.UUID;

/**
 * Optional FTB Teams bridge: tells whether a player owns their team (i.e. is its leader).
 * Reflection keeps FTB Teams optional, like LuckPerms elsewhere in the mod.
 */
public final class FTBTeamsBridge {
    private static boolean resolved;
    private static boolean available;
    private static Method apiMethod;
    private static Method managerMethod;
    private static Method playerTeamMethod;
    private static Method teamForPlayerMethod;
    private static Method ownerMethod;

    private FTBTeamsBridge() {}

    /** Owner UUID of the player's team, or {@code null} when FTB Teams is absent. */
    public static UUID ownerOf(UUID player) {
        if (player == null) return null;
        resolve();
        if (!available) return null;
        try {
            Object api = apiMethod.invoke(null);
            Object manager = managerMethod.invoke(api);
            Object optional = playerTeamMethod.invoke(manager, player);
            if (!(optional instanceof Optional<?> opt) || opt.isEmpty()) {
                optional = teamForPlayerMethod.invoke(manager, player);
            }
            if (!(optional instanceof Optional<?> opt) || opt.isEmpty()) return null;
            Object team = opt.get();
            Object owner = ownerMethod.invoke(team);
            if (!(owner instanceof UUID id)) return null;
            // FTB Teams hands out an all-zero UUID for "no owner" (solo/personal team);
            // treating that as a foreign owner hid every solo player from the boards.
            return id.getMostSignificantBits() == 0L && id.getLeastSignificantBits() == 0L ? null : id;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void resolve() {
        if (resolved) return;
        resolved = true;
        try {
            Class<?> apiClass = Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI");
            Class<?> apiIface = Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI$API");
            Class<?> managerClass = Class.forName("dev.ftb.mods.ftbteams.api.TeamManager");
            Class<?> teamClass = Class.forName("dev.ftb.mods.ftbteams.api.Team");
            apiMethod = apiClass.getMethod("api");
            managerMethod = apiIface.getMethod("getManager");
            playerTeamMethod = managerClass.getMethod("getPlayerTeamForPlayerID", UUID.class);
            teamForPlayerMethod = managerClass.getMethod("getTeamForPlayerID", UUID.class);
            ownerMethod = teamClass.getMethod("getOwner");
            available = true;
        } catch (Throwable ignored) {
            available = false;
        }
    }
}
