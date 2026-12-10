package com.coint.theme.mixin;

import com.coint.theme.VanillaSkin;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Custom track and knob for vanilla option sliders. */
@Mixin(AbstractSliderButton.class)
public abstract class AbstractSliderSkin {
    @Shadow(remap = false)
    protected double f_93577_;

    @Inject(method = "m_87963_", at = @At("HEAD"), cancellable = true, remap = false)
    private void coint$skinSlider(GuiGraphics graphics, int mouseX, int mouseY,
                                  float partialTick, CallbackInfo ci) {
        if (!VanillaSkin.enabled()) return;
        try {
            AbstractWidgetAccessor w = (AbstractWidgetAccessor) (Object) this;
            VanillaSkin.slider(graphics, w.coint$x(), w.coint$y(), w.coint$width(), w.coint$height(),
                    f_93577_, w.coint$active(), w.coint$hovered() || w.coint$focused(),
                    w.coint$alpha(), w.coint$message());
            ci.cancel();
        } catch (Throwable ignored) {
            // fall back to the vanilla slider
        }
    }
}
