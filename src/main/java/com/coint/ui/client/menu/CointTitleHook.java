package com.coint.ui.client.menu;

import com.coint.ui.client.ClientPrefs;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.fml.ModList;

/**
 * Swaps the vanilla title screen for {@link TitleFragment} via {@link ScreenEvent.Opening}.
 *
 * <p>The whole ModernUI half lives in the nested {@code Mui} class so that the event listener
 * itself loads fine on a client without ModernUI (the mod marks it as optional). FancyMenu keeps
 * its world-loading customisations: its layouts are keyed by screen class, and this screen is not
 * {@link TitleScreen}, so the pack's old title layout is simply not applied.</p>
 */
public final class CointTitleHook {
    private static boolean warned;
    private static boolean logged;
    private static volatile Screen currentTitle;

    private CointTitleHook() {}

    /** The COINT title screen instance while it is open, or {@code null}. */
    public static Screen currentTitle() {
        return currentTitle;
    }

    static void showRoutes(boolean show) {
        if (currentTitle != null && net.minecraft.client.Minecraft.getInstance().screen == currentTitle) {
            Mui.showRoutes(currentTitle, show);
        }
    }

    /** Callback for sub-screens (world list): ESC returns to the parent screen. */
    public static icyllis.modernui.mc.ScreenCallback subScreenCallback() {
        return Sub.CALLBACK;
    }

    private static final class Sub {
        private static final icyllis.modernui.mc.ScreenCallback CALLBACK =
                new icyllis.modernui.mc.ScreenCallback() {
                    @Override
                    public boolean isPauseScreen() {
                        return false;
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

    public static void handle(ScreenEvent.Opening event) {
        if (!(event.getNewScreen() instanceof TitleScreen)) return;
        if (!ClientPrefs.customMenu()) return;
        if (!ModList.get().isLoaded("modernui")) return;
        try {
            Mui.install(event);
            if (!logged) {
                logged = true;
                com.coint.ui.CointUiMod.LOGGER.info("[MENU] COINT title screen active");
            }
        } catch (Throwable t) {
            if (!warned) {
                warned = true;
                com.coint.ui.CointUiMod.LOGGER.warn("[MENU] custom title unavailable: {}", t.toString());
            }
        }
    }

    private static final class Mui {
        private static final icyllis.modernui.mc.ScreenCallback CALLBACK =
                new icyllis.modernui.mc.ScreenCallback() {
                    @Override
                    public boolean isPauseScreen() {
                        return false;
                    }

                    @Override
                    public boolean hasDefaultBackground() {
                        return false;
                    }

                    @Override
                    public boolean shouldBlurBackground() {
                        return false;
                    }

                    @Override
                    public boolean shouldClose() {
                        // ESC on the title screen must not drop the player into an empty state
                        return false;
                    }
                };

        private static void showRoutes(Screen screen, boolean show) {
            if (screen instanceof icyllis.modernui.mc.MuiScreen mui && mui.getFragment() instanceof TitleFragment title) {
                icyllis.modernui.mc.MuiModApi.postToUiThread(() -> title.showRoutes(show));
            }
        }

        private static void install(ScreenEvent.Opening event) {
            Screen parent = event.getNewScreen();
            Screen screen = icyllis.modernui.mc.MuiModApi.get()
                    .createScreen(new TitleFragment(), CALLBACK, parent);
            if (screen != null) {
                currentTitle = screen;
                event.setNewScreen(screen);
            }
        }
    }
}
