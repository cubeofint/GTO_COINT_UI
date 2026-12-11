package com.coint.blocks.stargate;

import com.gregtechceu.gtceu.api.registry.GTRegistries;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

/** Temporary diagnostic: reports the Stargate after GTRegistries.MACHINES is frozen. */
@Mod.EventBusSubscriber(modid = "coint_ui", bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class StargatePostFreezeProbe {
    private StargatePostFreezeProbe() {}

    @SubscribeEvent
    public static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            var gate = StargateRegistration.gate();
            if (gate == null) {
                StargateRegistration.debug("post-freeze gate is null");
                return;
            }
            try {
                StargateRegistration.debug("post-freeze inValues="
                        + GTRegistries.MACHINES.values().contains(gate)
                        + " shapes=" + gate.getMatchingShapes().size());
            } catch (Throwable t) {
                StargateRegistration.debug("post-freeze preview failed: " + t);
            }
        });
    }
}
