package com.coint.theme.mixin;

import com.coint.theme.VanillaSkin;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Recolours tooltip background and border; text and positioning stay vanilla. */
@Mixin(GuiGraphics.class)
public class TooltipSkin {
    @Redirect(method = "m_280497_",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphics;m_280024_(IIIIII)V"),
            remap = false)
    private void coint$tooltip(GuiGraphics graphics, int x1, int y1, int x2, int y2,
                               int colorFrom, int colorTo) {
        VanillaSkin.tooltipGradient(graphics, x1, y1, x2, y2, colorFrom, colorTo);
    }
}
