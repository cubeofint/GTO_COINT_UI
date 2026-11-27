package com.coint.cosmetics.client.mui;

import icyllis.modernui.mc.MuiModApi;
import icyllis.modernui.mc.ScreenCallback;
import net.minecraft.client.Minecraft;

/**
 * Entry point of the ModernUI cosmetics menu (the artboard from DESIGN_GUIDE).
 * Returns false when ModernUI is missing so the caller can fall back to the flat screen.
 */
public final class CosmeticMui {
    /** Menus must not pause the integrated server (consistent with COINT UI). */
    private static final ScreenCallback CALLBACK = new ScreenCallback() {
        @Override
        public boolean isPauseScreen() {
            return false;
        }
    };

    private CosmeticMui() {
    }

    public static boolean open() {
        return open(false);
    }

    /** Opens the menu; {@code tune} shows the draggable XYZ gizmo on the preview. */
    public static boolean open(boolean tune) {
        Minecraft mc = Minecraft.getInstance();
        try {
            var screen = MuiModApi.get().createScreen(new CosmeticFragment(tune), CALLBACK);
            mc.setScreen(screen);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }
}
