package com.coint.ui.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/**
 * Rebinding the menu key from our own settings tab.
 *
 * <p>The vanilla Controls screen renders broken over ModernUI in this pack, so the player presses
 * our "change" button and simply hits the wanted key — the next {@link ScreenEvent.KeyPressed}
 * captures it.</p>
 */
@Mod.EventBusSubscriber(modid = "coint_ui", value = Dist.CLIENT)
public final class KeyCapture {
    private static final List<Runnable> LISTENERS = new ArrayList<>();

    private static boolean pending;

    private KeyCapture() {}

    public static boolean isPending() {
        return pending;
    }

    public static void begin() {
        pending = true;
        notifyListeners();
    }

    public static void cancel() {
        pending = false;
        notifyListeners();
    }

    public static void addListener(Runnable r) {
        if (!LISTENERS.contains(r)) LISTENERS.add(r);
    }

    public static void removeListener(Runnable r) {
        LISTENERS.remove(r);
    }

    public static String keyName() {
        return ClientSetup.OPEN_HUD.getKey().getDisplayName().getString();
    }

    @SubscribeEvent
    public static void onKey(ScreenEvent.KeyPressed.Pre event) {
        if (!pending) return;
        if (applyKey(event.getKeyCode(), event.getScanCode())) {
            event.setCanceled(true);
        }
    }

    /**
     * Raw GLFW key event: ModernUI screens do not always forward keys through
     * {@link ScreenEvent.KeyPressed}, so this is the reliable path.
     */
    @SubscribeEvent
    public static void onRawKey(net.minecraftforge.client.event.InputEvent.Key event) {
        if (!pending) return;
        if (event.getAction() != org.lwjgl.glfw.GLFW.GLFW_PRESS) return;
        applyKey(event.getKey(), event.getScanCode());
    }

    private static boolean applyKey(int keyCode, int scanCode) {
        pending = false;
        if (keyCode == InputConstants.KEY_ESCAPE) {
            notifyListeners();
            return false;
        }
        KeyMapping mapping = ClientSetup.OPEN_HUD;
        mapping.setKey(InputConstants.getKey(keyCode, scanCode));
        KeyMapping.resetMapping();
        Minecraft.getInstance().options.save();
        notifyListeners();
        return true;
    }

    private static void notifyListeners() {
        for (Runnable r : new ArrayList<>(LISTENERS)) {
            try {
                r.run();
            } catch (Throwable ignored) {
                // one broken view must not stop the rest
            }
        }
    }
}
