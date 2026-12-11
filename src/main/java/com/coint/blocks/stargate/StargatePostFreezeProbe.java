package com.coint.blocks.stargate;

import com.gregtechceu.gtceu.api.registry.GTRegistries;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

/** Temporary diagnostic: reports the Stargate after GTRegistries.MACHINES is frozen. */
@Mod.EventBusSubscriber(modid = "coint_ui", bus = Mod.EventBusSubscriber.Bus.MOD)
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
                        + " keys=" + GTRegistries.MACHINES.keys().size()
                        + " values=" + GTRegistries.MACHINES.values().size()
                        + " renderXEI=" + gate.isRenderXEIPreview()
                        + " shapes=" + gate.getMatchingShapes().size());
            } catch (Throwable t) {
                StargateRegistration.debug("post-freeze preview failed: " + t);
            }
            try {
                var modFile = net.minecraftforge.fml.ModList.get().getModFileById("coint_ui").getFile();
                StargateRegistration.debug("resource probe="
                        + modFile.findResource("data", "coint_ui", "recipes", "photonic_workbench.json"));
            } catch (Throwable t) {
                StargateRegistration.debug("resource probe failed: " + t);
            }
            try {
                var server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
                if (server != null) {
                    var manager = server.getRecipeManager();
                    StargateRegistration.debug("server recipes all=" + manager.getRecipes().size()
                            + " cointUi=" + manager.getRecipes().stream()
                            .filter(r -> "coint_ui".equals(r.getId().getNamespace())).count());
                }
            } catch (Throwable t) {
                StargateRegistration.debug("server recipe probe failed: " + t);
            }
        });
    }
}
