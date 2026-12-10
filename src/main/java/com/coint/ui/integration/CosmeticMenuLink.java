package com.coint.ui.integration;

import net.minecraft.server.level.ServerPlayer;

import java.lang.reflect.Method;

/**
 * Server-side bridge that asks COINT Cosmetics to open its menu.
 *
 * <p>The cosmetics menu is server driven on purpose: the "open" packet carries the per-player
 * access lists (usable cosmetics, staff medals), so a client cannot fake them. We only call the
 * public {@code CosmeticNetwork.sendOpenMenu(...)} entry point through reflection — no policy
 * replacement, no private fields.</p>
 */
public final class CosmeticMenuLink {
    private static Method sendOpenMenu;
    private static boolean missing;

    private CosmeticMenuLink() {}

    /** True when the Cosmetics mod is loaded. */
    public static boolean available() {
        if (missing) return false;
        try {
            Class.forName("com.coint.cosmetics.network.CosmeticNetwork");
            return true;
        } catch (Throwable t) {
            missing = true;
            return false;
        }
    }

    /**
     * Tells the player's client to open the cosmetics screen.
     */
    public static boolean open(ServerPlayer player) {
        if (missing) return false;
        try {
            if (sendOpenMenu == null) {
                sendOpenMenu = Class.forName("com.coint.cosmetics.network.CosmeticNetwork")
                        .getMethod("sendOpenMenu", ServerPlayer.class);
            }
            sendOpenMenu.invoke(null, player);
            return true;
        } catch (ClassNotFoundException | NoSuchMethodException e) {
            missing = true;
            com.coint.ui.CointUiMod.LOGGER.warn("[COS] cosmetics API unavailable: {}", e.toString());
            return false;
        } catch (Throwable t) {
            // Do not disable the bridge on a transient invocation error: log the real cause and
            // let the next attempt retry (a bad cosmetic entry must not brick the menu).
            com.coint.ui.CointUiMod.LOGGER.warn("[COS] cannot open cosmetics menu", t);
            return false;
        }
    }
}
