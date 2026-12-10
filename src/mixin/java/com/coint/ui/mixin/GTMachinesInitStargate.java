package com.coint.ui.mixin;

import com.coint.blocks.stargate.StargateRegistration;
import com.gregtechceu.gtceu.common.data.GTMachines;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Registers the Stargate right before GTCEu freezes its machine registry.
 *
 * <p>{@code GTMachines.init()} ends with {@code GTRegistries.MACHINES.freeze()}, so the definition
 * must be added during this call. Injecting at HEAD avoids depending on the addon list, which is
 * read before other mods are constructed.</p>
 */
@Mixin(value = GTMachines.class, remap = false)
public class GTMachinesInitStargate {

    @Inject(method = "init", at = @At("HEAD"), remap = false)
    private static void coint$registerStargate(CallbackInfo ci) {
        StargateRegistration.debug("GTMachines.init HEAD");
        try {
            StargateRegistration.register();
        } catch (Throwable t) {
            StargateRegistration.debug("GTMachines.init registration failed: " + t);
            com.coint.ui.CointUiMod.LOGGER.error("[Stargate] GTMachines hook failed: {}", t.toString(), t);
        }
    }
}
