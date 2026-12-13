package com.coint.ui.client;

import com.coint.ui.network.BpNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * Opens the COINT Cosmetics menu from our own menu.
 *
 * <p>The cosmetics screen is opened by the server on purpose: its "open" packet carries the
 * per-player access lists (usable cosmetics, staff medals). So the sequence is:</p>
 * <ol>
 *   <li>close our screen — their handler ignores requests while another screen is open;</li>
 *   <li>ask the server to send the open packet (see {@code BpNetwork.OpenCosmeticsPacket}).</li>
 * </ol>
 */
public final class CosmeticsBridge {
    private static final String NETWORK_CLASS = "com.coint.cosmetics.network.CosmeticNetwork";

    private CosmeticsBridge() {}

    /** True when the Cosmetics mod is loaded on the client. */
    public static boolean available() {
        try {
            Class.forName(NETWORK_CLASS);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static long lastRequest;

    /** Swaps our menu for the cosmetics one (via the server). */
    public static boolean request() {
        Minecraft mc = Minecraft.getInstance();
        long now = System.currentTimeMillis();
        if (now - lastRequest < 400L) {
            return false;
        }
        lastRequest = now;
        com.coint.ui.CointUiMod.LOGGER.info("[COS] click -> request cosmetics menu (available={})",
                available());
        mc.execute(() -> {
            // Their client handler bails out when a screen is open, so free the screen first.
            mc.setScreen(null);
            BpNetwork.CHANNEL.sendToServer(new BpNetwork.OpenCosmeticsPacket());
        });
        return true;
    }

    private static void message(Minecraft mc) {
        if (mc.player != null) {
            mc.player.sendSystemMessage(Component.literal(
                    "§6[COINT] §7Косметика недоступна (мод COINT_Cosmetics не найден)."));
        }
    }
}
