package com.coint.economy.client.mui;

import com.coint.economy.CointEconomyMod;

/** Entry point of the ModernUI trading terminal (90% screen artboard). */
public final class TerminalDashboard {
    private TerminalDashboard() {
    }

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

    /** Opens the terminal unless it is already the current screen (packet refreshes must not reopen it). */
    public static void openIfClosed() {
        try {
            var mc = net.minecraft.client.Minecraft.getInstance();
            if (mc.screen instanceof icyllis.modernui.mc.MuiScreen mui
                    && mui.getFragment() instanceof TerminalFragment) {
                return;
            }
        } catch (Throwable ignored) {
        }
        open();
    }

    public static boolean open() {
        try {
            var mc = net.minecraft.client.Minecraft.getInstance();
            mc.setScreen(icyllis.modernui.mc.MuiModApi.get()
                    .createScreen(new TerminalFragment(), CALLBACK));
            return true;
        } catch (Throwable t) {
            CointEconomyMod.LOGGER.warn("[ECO] cannot open terminal: {}", t.toString());
            return false;
        }
    }
}
