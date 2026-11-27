package com.coint.ui.api;

import net.minecraft.server.level.ServerPlayer;

/**
 * Public entry point for admin / event notifications.
 *
 * <p>Anything that wants to tell a player something (a quest chain finished, a world boss spawned,
 * maintenance in 5 minutes) simply calls one of these — no packet code needed:</p>
 *
 * <pre>
 *   Notifications.to(player, "Событие начнётся через 5 минут");
 *   Notifications.broadcast("Сервер уходит на перезагрузку");
 * </pre>
 *
 * <p>Client side they are queued and shown one after another in the left-middle zone.</p>
 */
public final class Notifications {
    private Notifications() {}

    /** Shows the notification to one player. */
    public static void to(ServerPlayer player, String text) {
        com.coint.ui.network.BpNetwork.notify(player, text);
    }

    /** Shows the notification to everyone online. */
    public static void broadcast(String text) {
        com.coint.ui.network.BpNetwork.notifyAll(text);
    }
}
