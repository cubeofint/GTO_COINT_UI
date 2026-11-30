package com.coint.ui.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Rebinding keys from our own settings tab.
 *
 * <p>The vanilla Controls screen renders broken over ModernUI in this pack, so the player presses
 * our "change" button and simply hits the wanted key/combo - the next raw key event captures it.
 * Vanilla {@link KeyMapping} cannot represent modifier combos, so the radio binding is stored as
 * a GLFW key code + modifier mask.</p>
 */
@Mod.EventBusSubscriber(modid = "coint_ui", value = Dist.CLIENT)
public final class KeyCapture {
    public static final int MOD_MASK = GLFW.GLFW_MOD_SHIFT | GLFW.GLFW_MOD_CONTROL
            | GLFW.GLFW_MOD_ALT | GLFW.GLFW_MOD_SUPER;

    private static final List<Runnable> LISTENERS = new ArrayList<>();

    private static boolean pending;
    private static BiConsumer<Integer, Integer> comboCapture;

    private KeyCapture() {}

    public static boolean isPending() {
        return pending;
    }

    public static boolean isComboPending() {
        return comboCapture != null;
    }

    public static void begin() {
        pending = true;
        comboCapture = null;
        notifyListeners();
    }

    /** Captures one key press with its Ctrl/Alt/Shift modifiers (for the radio combo). */
    public static void beginCombo(BiConsumer<Integer, Integer> onCaptured) {
        pending = false;
        comboCapture = onCaptured;
        notifyListeners();
    }

    public static void cancel() {
        pending = false;
        comboCapture = null;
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

    /** Human readable combo, e.g. "Shift+N". */
    public static String comboName(int key, int mods) {
        StringBuilder sb = new StringBuilder();
        if ((mods & GLFW.GLFW_MOD_CONTROL) != 0) sb.append("Ctrl+");
        if ((mods & GLFW.GLFW_MOD_ALT) != 0) sb.append("Alt+");
        if ((mods & GLFW.GLFW_MOD_SHIFT) != 0) sb.append("Shift+");
        sb.append(keyName(key));
        return sb.toString();
    }

    /** Human readable name of a single GLFW key ("Left Alt", "N", ...). */
    public static String keyName(int key) {
        try {
            return InputConstants.Type.KEYSYM.getOrCreate(key).getDisplayName().getString();
        } catch (Throwable t) {
            return "Key " + key;
        }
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
        if (event.getAction() != GLFW.GLFW_PRESS) return;

        BiConsumer<Integer, Integer> capture = comboCapture;
        if (capture != null) {
            int key = event.getKey();
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                comboCapture = null;
                notifyListeners();
                return;
            }
            if (isModifier(key)) {
                // Wait for the actual key: Shift/Ctrl/Alt themselves are modifiers.
                return;
            }
            comboCapture = null;
            capture.accept(key, event.getModifiers() & MOD_MASK);
            notifyListeners();
            return;
        }

        if (!pending) return;
        applyKey(event.getKey(), event.getScanCode());
    }

    private static boolean isModifier(int key) {
        return key == GLFW.GLFW_KEY_LEFT_SHIFT || key == GLFW.GLFW_KEY_RIGHT_SHIFT
                || key == GLFW.GLFW_KEY_LEFT_CONTROL || key == GLFW.GLFW_KEY_RIGHT_CONTROL
                || key == GLFW.GLFW_KEY_LEFT_ALT || key == GLFW.GLFW_KEY_RIGHT_ALT
                || key == GLFW.GLFW_KEY_LEFT_SUPER || key == GLFW.GLFW_KEY_RIGHT_SUPER;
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
