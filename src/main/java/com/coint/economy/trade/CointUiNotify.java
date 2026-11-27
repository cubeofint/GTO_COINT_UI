package com.coint.economy.trade;

import net.minecraft.server.level.ServerPlayer;

import java.lang.reflect.Method;

/**
 * Optional bridge to COINT UI's notification API.
 *
 * <p>When COINT UI is installed, sale notifications are rendered by its own styled card
 * ({@code com.coint.ui.api.Notifications}). Economy is built without a compile dependency on it,
 * so the call is reflective and silently falls back to the vanilla toast packet.</p>
 */
public final class CointUiNotify {
    private static Method method;
    private static boolean resolved;

    private CointUiNotify() {
    }

    /** @return true when COINT UI accepted the notification. */
    public static boolean send(ServerPlayer player, String text) {
        if (player == null || text == null || text.isBlank()) {
            return false;
        }
        try {
            if (!resolved) {
                resolved = true;
                Class<?> api = Class.forName("com.coint.ui.api.Notifications");
                method = api.getMethod("to", ServerPlayer.class, String.class);
            }
            if (method == null) {
                return false;
            }
            method.invoke(null, player, text);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
