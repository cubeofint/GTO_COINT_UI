package com.coint.blocks.stargate;

import com.coint.ui.CointUiMod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * Late fallback for the Stargate registration.
 *
 * <p>Normally {@code GTOMachines#init} registers the machine through the mixin; if that hook was
 * not applied (different GTOCore build), this tries once more during common setup and logs the
 * failure instead of silently shipping a mod without the controller.</p>
 */
@Mod.EventBusSubscriber(modid = "coint_ui", bus = Mod.EventBusSubscriber.Bus.MOD)
public final class StargateSetup {

    private StargateSetup() {}

    @SubscribeEvent
    public static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            if (StargateRegistration.gate() != null) return;
            StargateRegistration.debug("common setup fallback");
            try {
                StargateRegistration.register();
            } catch (Throwable t) {
                CointUiMod.LOGGER.error("[Stargate] late registration failed: {}", t.toString(), t);
            }
        });
    }
}
