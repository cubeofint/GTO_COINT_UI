package com.coint.economy.client.mui;

import com.coint.economy.CointEconomyMod;

/**
 * Entry point for the Economy admin dashboard (ModernUI screen).
 *
 * <p>Same recipe as {@code com.coint.ui.client.mui.MuiDashboard}: the screen must never
 * pause the integrated server, no gaussian blur and no vanilla dirt backdrop. Opened only
 * from the server ({@code EconomyNetwork.OpenDashboardPacket}) after permission checks.</p>
 */
public final class EconomyDashboard {
    private EconomyDashboard() {}

    private static final icyllis.modernui.mc.ScreenCallback CALLBACK =
            new icyllis.modernui.mc.ScreenCallback() {
                @Override
                public boolean isPauseScreen() {
                    return false;
                }

                @Override
                public boolean shouldBlurBackground() {
                    return false;
                }

                @Override
                public boolean hasDefaultBackground() {
                    return false;
                }
            };

    /** @return true when the ModernUI screen was opened. */
    public static boolean open() {
        try {
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            mc.setScreen(icyllis.modernui.mc.MuiModApi.get().createScreen(new EconomyFragment(), CALLBACK));
            return true;
        } catch (Throwable t) {
            com.coint.economy.CointEconomyMod.LOGGER.warn("[ECO] cannot open dashboard: {}", t.toString());
            return false;
        }
    }
}
