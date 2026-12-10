package com.coint.ui.mixin;

import com.coint.blocks.stargate.StargateRegistration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Registers the GT Stargate machine at the tail of GTOCore's machine list initialisation.
 *
 * <p>Same hook point the Boss Simulation Chamber uses. Diagnostics go to a file because Forge
 * drops early INFO logging from mod constructors.</p>
 */
@Mixin(targets = "com.gtocore.common.data.GTOMachines", remap = false)
public class GtoMachinesInit {

    @Inject(method = "init", at = @At("TAIL"), remap = false)
    private static void coint$registerStargate(CallbackInfo ci) {
        StargateRegistration.debug("GTOMachines.init hook fired");
        try {
            StargateRegistration.register();
            StargateRegistration.debug("GTOMachines.init hook done");
        } catch (Throwable t) {
            StargateRegistration.debug("GTOMachines.init hook failed: " + t);
            com.coint.ui.CointUiMod.LOGGER.error("[Stargate] GTOMachines hook failed: {}", t.toString(), t);
        }
    }
}
