package com.coint.theme.mixin;

import com.coint.theme.VanillaSkin;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Recolours the EditBox border/background, text and cursor stay vanilla. */
@Mixin(EditBox.class)
public class EditBoxSkin {
    @Redirect(method = "m_87963_",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphics;m_280509_(IIIII)V"),
            remap = false)
    private void coint$fill(GuiGraphics graphics, int x1, int y1, int x2, int y2, int color) {
        VanillaSkin.editBoxFill(graphics, x1, y1, x2, y2, color);
    }
}
