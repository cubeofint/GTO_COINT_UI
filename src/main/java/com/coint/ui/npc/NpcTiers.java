package com.coint.ui.npc;

import net.minecraft.server.level.ServerPlayer;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Locale;

/**
 * Reads the player's GregTech era.
 *
 * <p>The canonical source is {@code COINT_Economy}'s {@code TradeTiers.playerTier}: it honours
 * LuckPerms progression nodes and the scoreboard team the pack uses for eras. The UI mod has no
 * compile dependency on economy, so the call goes through reflection. When economy is missing we
 * fall back to the player's scoreboard team, which is how the pack currently assigns eras.</p>
 */
public final class NpcTiers {

    /** Same order as {@code EconomyConfig.DEFAULT_TRADE_TIERS} (with stone prepended). */
    private static final List<String> FALLBACK = List.of(
            "stone", "steam", "ulv", "lv", "mv", "hv", "ev", "iv", "luv", "zpm",
            "uv", "uhv", "uev", "uiv", "uxv", "opv", "max");

    private static boolean probed;
    private static boolean economy;
    private static Method playerTier;
    private static Method index;
    private static Method name;

    private NpcTiers() {}

    private static synchronized void probe() {
        if (probed) return;
        probed = true;
        try {
            Class<?> trade = Class.forName("com.coint.economy.trade.TradeTiers");
            playerTier = trade.getMethod("playerTier", ServerPlayer.class);
            index = trade.getMethod("index", String.class);
            name = trade.getMethod("name", int.class);
            economy = true;
        } catch (Throwable ignored) {
            economy = false;
        }
    }

    /** Highest era index the player holds, or -1 when no era is assigned. */
    public static int of(ServerPlayer player) {
        if (player == null) return -1;
        probe();
        if (economy && playerTier != null) {
            try {
                Object value = playerTier.invoke(null, player);
                if (value instanceof Number number && number.intValue() >= 0) {
                    return number.intValue();
                }
            } catch (Throwable ignored) {
                // fall through to the scoreboard team
            }
        }
        if (player.getTeam() != null) {
            int team = index(player.getTeam().getName());
            if (team >= 0) return team;
        }
        return -1;
    }

    /** Era index by name; -1 when unknown. */
    public static int index(String tier) {
        if (tier == null || tier.isBlank()) return -1;
        probe();
        if (economy && index != null) {
            try {
                Object value = index.invoke(null, tier);
                if (value instanceof Number number) return number.intValue();
            } catch (Throwable ignored) {
                // fall back
            }
        }
        return FALLBACK.indexOf(normalize(tier));
    }

    /** Display name of an era index, e.g. {@code LV}; {@code —} when unset. */
    public static String name(int tier) {
        if (tier < 0) return "—";
        probe();
        if (economy && name != null) {
            try {
                Object value = name.invoke(null, tier);
                if (value instanceof String string) return string;
            } catch (Throwable ignored) {
                // fall back
            }
        }
        return tier < FALLBACK.size() ? FALLBACK.get(tier).toUpperCase(Locale.ROOT) : "—";
    }

    private static String normalize(String tier) {
        return tier == null ? "" : tier.trim().toLowerCase(Locale.ROOT);
    }
}
