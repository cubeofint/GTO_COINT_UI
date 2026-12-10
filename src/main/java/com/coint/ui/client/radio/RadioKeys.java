package com.coint.ui.client.radio;

import com.coint.ui.client.ClientPrefs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/**
 * Radio hotkey.
 *
 * <p>Vanilla {@link KeyMapping} cannot express modifier combos, so the radio binding is handled
 * from the raw key event: GLFW key code + modifier mask, stored in {@link ClientPrefs}. The combo
 * only opens the panel; playback is started manually from the panel or the widget.</p>
 */
@Mod.EventBusSubscriber(modid = "coint_ui", value = Dist.CLIENT)
public final class RadioKeys {
    public static final int MOD_MASK = GLFW.GLFW_MOD_SHIFT | GLFW.GLFW_MOD_CONTROL
            | GLFW.GLFW_MOD_ALT | GLFW.GLFW_MOD_SUPER;

    private RadioKeys() {
    }

    public static void toggleRadio() {
        RadioPlayer.setVolume(ClientPrefs.radioVolume());
        Minecraft mc = Minecraft.getInstance();
        if (RadioPlayer.isOn()) {
            RadioPlayer.stop();
            // Pausing keeps the widget on screen; it is hidden only via the panel toggle.
            if (mc.player != null) {
                mc.player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                        com.coint.ui.client.L10n.tr("coint_ui.radio.off")), true);
            }
        } else {
            RadioStation station = RadioStations.byId(ClientPrefs.radioStation());
            RadioPlayer.play(station);
            ClientPrefs.setRadioStation(station.id());
            ClientPrefs.setRadioOn(true);
            if (mc.player != null) {
                mc.player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                        com.coint.ui.client.L10n.tr("coint_ui.radio.on", station.name())), true);
            }
        }
    }

    public static void play(RadioStation station) {
        if (station == null) return;
        RadioPlayer.setVolume(ClientPrefs.radioVolume());
        RadioPlayer.play(station);
        ClientPrefs.setRadioStation(station.id());
        ClientPrefs.setRadioOn(true);
    }

    public static void stop() {
        RadioPlayer.stop();
        ClientPrefs.setRadioOn(false);
    }

    @SubscribeEvent
    public static void onKey(InputEvent.Key event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (mc.screen != null && !(mc.screen instanceof RadioScreen)) return;
        if (event.getAction() != GLFW.GLFW_PRESS) return;
        if (!matchesBinding(event.getKey(), event.getModifiers())) return;
        openPanel();
    }

    /** Shift+N (or the bound combo): open the full radio screen, or minimize it back to the widget. */
    public static void openPanel() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof RadioScreen) {
            mc.setScreen(null);
            return;
        }
        // Never auto-start: the player presses play in the panel.
        RadioScreen.open();
    }

    /**
     * The HUD opens on a plain {@code N}. When the radio combo uses the same key with modifiers,
     * the HUD must not open on Shift+N as well.
     */
    public static boolean blocksHudKey() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getWindow() == null) return false;
        if (ClientPrefs.radioKey() != com.mojang.blaze3d.platform.InputConstants.KEY_N) return false;
        if ((ClientPrefs.radioMods() & MOD_MASK) == 0) return false;
        return currentModifiers(mc) == (ClientPrefs.radioMods() & MOD_MASK);
    }

    @SubscribeEvent
    public static void onLogin(ClientPlayerNetworkEvent.LoggingIn event) {
        RadioPlayer.setVolume(ClientPrefs.radioVolume());
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        RadioPlayer.stop();
    }

    private static boolean matchesBinding(int key, int mods) {
        if (key != ClientPrefs.radioKey()) return false;
        return (mods & MOD_MASK) == (ClientPrefs.radioMods() & MOD_MASK);
    }

    private static int currentModifiers(Minecraft mc) {
        long window = mc.getWindow().getWindow();
        int mods = 0;
        if (down(window, GLFW.GLFW_KEY_LEFT_SHIFT) || down(window, GLFW.GLFW_KEY_RIGHT_SHIFT)) {
            mods |= GLFW.GLFW_MOD_SHIFT;
        }
        if (down(window, GLFW.GLFW_KEY_LEFT_CONTROL) || down(window, GLFW.GLFW_KEY_RIGHT_CONTROL)) {
            mods |= GLFW.GLFW_MOD_CONTROL;
        }
        if (down(window, GLFW.GLFW_KEY_LEFT_ALT) || down(window, GLFW.GLFW_KEY_RIGHT_ALT)) {
            mods |= GLFW.GLFW_MOD_ALT;
        }
        return mods;
    }

    private static boolean down(long window, int key) {
        return com.mojang.blaze3d.platform.InputConstants.isKeyDown(window, key);
    }
}
