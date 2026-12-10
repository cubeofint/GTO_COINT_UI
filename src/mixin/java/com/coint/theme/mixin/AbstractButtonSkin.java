package com.coint.theme.mixin;

import com.coint.theme.VanillaSkin;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Replaces the vanilla button background/texture with the COINT panel style. */
@Mixin(AbstractButton.class)
public abstract class AbstractButtonSkin {
    @Inject(method = "m_87963_", at = @At("HEAD"), cancellable = true, remap = false)
    private void coint$skinButton(GuiGraphics graphics, int mouseX, int mouseY,
                                  float partialTick, CallbackInfo ci) {
        if (!VanillaSkin.enabled()) return;
        try {
            AbstractWidgetAccessor w = (AbstractWidgetAccessor) (Object) this;
            VanillaSkin.button(graphics, w.coint$x(), w.coint$y(), w.coint$width(), w.coint$height(),
                    w.coint$active(), w.coint$hovered() || w.coint$focused(), w.coint$alpha(),
                    w.coint$message());
            ci.cancel();
        } catch (Throwable ignored) {
            // fall back to the vanilla widget if the accessor is unavailable
        }
    }
}
