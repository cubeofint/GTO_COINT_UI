package com.coint.ui.client;

import com.coint.ui.CointUiMod;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.ConnectionData;
import net.minecraftforge.network.NetworkHooks;

/**
 * Client-side capability probe: is the current server running COINT UI?
 *
 * <p>The mod is optional on the server side (players may join a hub without it). During the
 * Forge handshake the remote channel table is stored in {@link ConnectionData}; we treat the
 * main {@code coint_ui:main} channel as the marker of a full home server. On a missing /
 * vanilla / third-party server all server-backed features are unavailable and the menu shows
 * the "limited functionality" banner.</p>
 */
public final class ServerCompat {
    private static final ResourceLocation MAIN_CHANNEL =
            new ResourceLocation(CointUiMod.MOD_ID, "main");

    private ServerCompat() {}

    /** True when the current connection has the COINT UI server channels (including singleplayer). */
    public static boolean isHomeServer() {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc == null || mc.getConnection() == null) return false;
            var connection = mc.getConnection().getConnection();
            if (connection == null || NetworkHooks.isVanillaConnection(connection)) return false;
            ConnectionData data = NetworkHooks.getConnectionData(connection);
            return data != null && data.getChannels() != null
                    && data.getChannels().containsKey(MAIN_CHANNEL);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** True while connected to a server without COINT UI (hub / foreign server). */
    public static boolean isLimited() {
        return !isHomeServer();
    }
}
