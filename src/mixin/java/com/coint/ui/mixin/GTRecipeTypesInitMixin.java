package com.coint.ui.mixin;

import com.coint.recipes.CointRecipeTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * GTCEu freezes its recipe-type registry at the tail of {@code GTRecipeTypes.init()}.
 * Register COINT's types at the head, while the registry is still open.
 */
@Mixin(targets = "com.gregtechceu.gtceu.common.data.GTRecipeTypes", remap = false)
public class GTRecipeTypesInitMixin {

    @Inject(method = "init", at = @At("HEAD"), remap = false)
    private static void coint$registerRecipeTypes(CallbackInfo ci) {
        try {
            CointRecipeTypes.registerEarly();
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.error("[COINT] failed to register recipe types early", t);
        }
    }
}
