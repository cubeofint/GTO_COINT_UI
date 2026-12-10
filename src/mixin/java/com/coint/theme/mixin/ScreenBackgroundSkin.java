package com.coint.theme.mixin;

import com.coint.theme.VanillaSkin;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.screens.OptionsSubScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Cosmic background for vanilla options screens only; the world stays visible elsewhere. */
@Mixin(Screen.class)
public abstract class ScreenBackgroundSkin {
    @Shadow(remap = false)
    public int f_96543_;

    @Shadow(remap = false)
    public int f_96544_;

    private boolean coint$isOptions() {
        Object self = this;
        if (self instanceof AbstractContainerScreen) return false;
        String name = self.getClass().getName();
        if (name.startsWith("dev.emi") || name.contains("ChatScreen")) return false;
        return name.contains("Options")
                || name.contains("Settings")
                || name.contains("LanguageSelect")
                || name.contains("ControlsScreen")
                || name.contains("PackSelection");
    }

    @Inject(method = "m_280039_", at = @At("HEAD"), cancellable = true, remap = false)
    private void coint$dirtBackground(GuiGraphics graphics, CallbackInfo ci) {
        if (!VanillaSkin.enabled() || !coint$isOptions()) return;
        try {
            VanillaSkin.optionsBackground(graphics, f_96543_, f_96544_);
            ci.cancel();
        } catch (Throwable ignored) {
            // fall back to vanilla
        }
    }

    @Inject(method = "m_280273_", at = @At("HEAD"), cancellable = true, remap = false)
    private void coint$screenBackground(GuiGraphics graphics, CallbackInfo ci) {
        if (!VanillaSkin.enabled() || !coint$isOptions()) return;
        try {
            VanillaSkin.optionsBackground(graphics, f_96543_, f_96544_);
            ci.cancel();
        } catch (Throwable ignored) {
            // fall back to vanilla
        }
    }
}
