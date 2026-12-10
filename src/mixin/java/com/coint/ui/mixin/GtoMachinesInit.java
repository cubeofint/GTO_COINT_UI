package com.coint.ui.mixin;

import com.coint.blocks.stargate.StargateRegistration;
import net.minecraftforge.common.MinecraftForge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Registers the Stargate machine at the tail of GTOCore's machine list initialisation.
 *
 * <p>Same hook point the Boss Simulation Chamber uses: GTCEu definitions must exist while GTOCore
 * is still building its machine registry.</p>
 */
@Mixin(targets = "com.gtocore.common.data.GTOMachines", remap = false)
public class GtoMachinesInit {

    @Inject(method = "init", at = @At("TAIL"), remap = false)
    private static void coint$registerStargate(CallbackInfo ci) {
        com.coint.ui.CointUiMod.LOGGER.info("[Stargate] GTOMachines.init hook fired");
        try {
            StargateRegistration.register();
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.error("[Stargate] registration failed: {}", t.toString(), t);
        }
    }
}
