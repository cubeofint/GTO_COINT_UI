package com.coint.ui.client.menu;

import com.coint.ui.client.ClientPrefs;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.fml.ModList;

/** Replaces the vanilla pause screen with {@link PauseFragment} when opened. */
public final class CointPauseHook {
    private static boolean warned;

    private CointPauseHook() {}

    public static void handle(ScreenEvent.Opening event) {
        if (!(event.getNewScreen() instanceof PauseScreen)) return;
        if (!ClientPrefs.customMenu()) return;
        if (!ModList.get().isLoaded("modernui")) return;
        try {
            Screen screen = icyllis.modernui.mc.MuiModApi.get()
                    .createScreen(new PauseFragment(), Callback.INSTANCE, event.getCurrentScreen());
            if (screen != null) event.setNewScreen(screen);
        } catch (Throwable t) {
            if (!warned) {
                warned = true;
                com.coint.ui.CointUiMod.LOGGER.warn("[MENU] custom pause unavailable: {}", t.toString());
            }
        }
    }

    private static final class Callback {
        private static final icyllis.modernui.mc.ScreenCallback INSTANCE =
                new icyllis.modernui.mc.ScreenCallback() {
                    @Override
                    public boolean isPauseScreen() {
                        return true;
                    }

                    @Override
                    public boolean hasDefaultBackground() {
                        return false;
                    }

                    @Override
                    public boolean shouldBlurBackground() {
                        return false;
                    }
                };
    }
}
