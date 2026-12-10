package com.coint.ui.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.client.gui.screens.Overlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Covers every later resource reload (F3+T, a broken resource pack forcing a vanilla pack reset,
 * shader reload). The first overlay comes from {@code NoVizFallback.loadingOverlay}; all following
 * ones are created by {@code Minecraft.reloadResourcePacks} and passed to {@code setOverlay}.
 *
 * <p>{@code setOverlay} is {@code m_91151_} in SRG; the SRG name is used with {@code remap = false}
 * because the project has no mixin refmap. If a future mapping changes, the injector is skipped
 * (defaultRequire 0) and the vanilla splash is used.</p>
 */
@Mixin(Minecraft.class)
public class LoadingOverlaySwap {
    @ModifyVariable(method = "m_91151_", at = @At("HEAD"), argsOnly = true, remap = false)
    private Overlay coint$useCointSplash(Overlay overlay) {
        if (!(overlay instanceof LoadingOverlay)) return overlay;
        if (overlay.getClass().getName().equals("com.coint.ui.client.menu.CointLoadingOverlay")) {
            return overlay;
        }
        try {
            Class<?> type = Class.forName("com.coint.ui.client.menu.CointLoadingOverlay");
            Object wrapped = type.getMethod("wrap", LoadingOverlay.class).invoke(null, overlay);
            return wrapped instanceof Overlay ? (Overlay) wrapped : overlay;
        } catch (Throwable ignored) {
            return overlay;
        }
    }
}
