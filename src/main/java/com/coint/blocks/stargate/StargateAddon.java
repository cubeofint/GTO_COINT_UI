package com.coint.blocks.stargate;

import com.coint.blocks.core.CointBlocksMod;
import com.gregtechceu.gtceu.api.addon.IGTAddon;
import com.gregtechceu.gtceu.api.registry.registrate.GTRegistrate;

/**
 * GTCEu addon entry point for the Stargate.
 *
 * <p>This is the supported way to add machines: GTCEu collects {@link IGTAddon}s during startup
 * and calls {@link #registerMachiness()} while the machine registry is still open, so no mixin into
 * GTOCore is required.</p>
 */
public final class StargateAddon implements IGTAddon {
    public static final StargateAddon INSTANCE = new StargateAddon();

    private StargateAddon() {}

    @Override
    public GTRegistrate getRegistrate() {
        return StargateRegistration.REGISTRATE;
    }

    @Override
    public String addonModId() {
        return CointBlocksMod.MOD_ID;
    }

    @Override
    public void registerMachiness() {
        StargateRegistration.debug("addon.registerMachiness()");
        StargateRegistration.register();
    }
}
