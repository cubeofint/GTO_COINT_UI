package com.coint.theme.mixin;

import com.coint.theme.EmiSkin;
import dev.emi.emi.runtime.EmiDrawContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Recolours the fills EMI uses for its sidebar, panels and recipe widgets. Item icons and text are
 * drawn by other EmiDrawContext methods, so they stay untouched.
 */
@Mixin(targets = "dev.emi.emi.screen.EmiScreenManager", remap = false)
public class EmiSkinMixin {
    @Redirect(method = "drawBackground",
            at = @At(value = "INVOKE",
                    target = "Ldev/emi/emi/runtime/EmiDrawContext;fill(IIIII)V"),
            remap = false)
    private void coint$emiBackground(EmiDrawContext ctx, int x1, int y1, int x2, int y2, int color) {
        EmiSkin.fill(ctx, x1, y1, x2, y2, color);
    }

    @Redirect(method = "renderWidgets",
            at = @At(value = "INVOKE",
                    target = "Ldev/emi/emi/runtime/EmiDrawContext;fill(IIIII)V"),
            remap = false)
    private void coint$emiWidgets(EmiDrawContext ctx, int x1, int y1, int x2, int y2, int color) {
        EmiSkin.fill(ctx, x1, y1, x2, y2, color);
    }
}
