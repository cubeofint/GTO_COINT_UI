package com.coint.ui.leaderboard;

import net.minecraft.server.level.ServerPlayer;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Optional FTB Ranks bridge.
 *
 * <p>Forge modpacks usually rank players with FTB Ranks (the {@code [Stone]} chat prefix),
 * not with LuckPerms, and LuckPerms on a proxy is invisible to this mod. The tech race and
 * the staff filter therefore read both providers: every rank id and display name is matched
 * case-insensitively against the configured tier list.</p>
 */
public final class FtbRanksBridge {
    private static boolean resolved;
    private static boolean available;
    private static Method managerMethod;
    private static Method getRanksMethod;
    private static Method getIdMethod;
    private static Method getNameMethod;

    private FtbRanksBridge() {
    }

    /** Lower-case rank ids and display names; empty when FTB Ranks is absent. */
    public static Set<String> keys(ServerPlayer player) {
        Set<String> out = new HashSet<>();
        if (player == null) return out;
        resolve();
        if (!available) return out;
        try {
            Object manager = managerMethod.invoke(null);
            Object ranks = getRanksMethod.invoke(manager, player);
            if (ranks instanceof Collection<?> collection) {
                for (Object rank : collection) {
                    if (rank == null) continue;
                    add(out, rank, getIdMethod);
                    add(out, rank, getNameMethod);
                }
            }
        } catch (Throwable ignored) {
            // API change or ranks not loaded yet: fall through with whatever was collected
        }
        return out;
    }

    private static void add(Set<String> out, Object rank, Method method) {
        try {
            Object value = method.invoke(rank);
            if (value instanceof String text && !text.isBlank()) {
                out.add(text.toLowerCase(Locale.ROOT));
            }
        } catch (Throwable ignored) {
            // one bad rank must not hide the others
        }
    }

    private static void resolve() {
        if (resolved) return;
        resolved = true;
        try {
            Class<?> api = Class.forName("dev.ftb.mods.ftbranks.api.FTBRanksAPI");
            Class<?> managerType = Class.forName("dev.ftb.mods.ftbranks.api.RankManager");
            Class<?> rankType = Class.forName("dev.ftb.mods.ftbranks.api.Rank");
            managerMethod = api.getMethod("manager");
            getRanksMethod = managerType.getMethod("getRanks", ServerPlayer.class);
            getIdMethod = rankType.getMethod("getId");
            getNameMethod = rankType.getMethod("getName");
            available = true;
        } catch (Throwable ignored) {
            available = false;
        }
    }
}
