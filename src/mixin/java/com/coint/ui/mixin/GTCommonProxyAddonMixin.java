package com.coint.ui.mixin;

import com.coint.blocks.stargate.StargateAddon;
import com.gregtechceu.gtceu.api.addon.AddonFinder;
import com.gregtechceu.gtceu.common.CommonProxy;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Queues the COINT addon before GTCEu builds its machine registry.
 *
 * <p>{@code CommonProxy.init()} calls {@code GTMachines.init()}, which asks every {@link IGTAddon}
 * to register its machines and then freezes the registry — so the addon must be in
 * {@link AddonFinder} before that method body runs.</p>
 */
@Mixin(value = CommonProxy.class, remap = false)
public class GTCommonProxyAddonMixin {

    @Inject(method = "init", at = @At("HEAD"), remap = false)
    private static void coint$queueStargateAddon(CallbackInfo ci) {
        try {
            AddonFinder.add(StargateAddon.INSTANCE);
            com.coint.ui.CointUiMod.LOGGER.info("[Stargate] addon queued before GT machines init");
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.error("[Stargate] cannot queue addon: {}", t.toString(), t);
        }
    }
}
