package com.coint.ui;

import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(CointUiMod.MOD_ID)
public class CointUiMod {
    public static final String MOD_ID = "coint_ui";
    public static final Logger LOGGER = LoggerFactory.getLogger("COINT UI");

    public CointUiMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        com.coint.ui.npc.NpcRegistry.ENTITIES.register(modBus);
        com.coint.ui.network.BpNetwork.register();
        com.coint.ui.network.NpcNetwork.register();
        com.coint.ui.network.CaseNetwork.register();
        com.coint.ui.network.PollNetwork.register();
        com.coint.economy.CointEconomyMod.init(modBus);
        com.coint.cosmetics.CosmeticMod.init(modBus);
        com.coint.blocks.core.CointBlocksMod.init(modBus);
        com.coint.blocks.stargate.StargateRegistration.debug("mod constructor");
        com.coint.blocks.stargate.StargateRegistration.registerEventListeners(modBus);
        // Supported GTCEu path: the addon registers machines during GT's own init phase.
        try {
            com.gregtechceu.gtceu.api.addon.AddonFinder.add(
                    com.coint.blocks.stargate.StargateAddon.INSTANCE);
            com.coint.blocks.stargate.StargateRegistration.debug("addon queued in constructor");
            LOGGER.info("[Stargate] GT addon queued");
        } catch (Throwable t) {
            com.coint.blocks.stargate.StargateRegistration.debug("addon queue failed: " + t);
            LOGGER.warn("[Stargate] cannot queue GT addon: {}", t.toString());
        }
        LOGGER.info("COINT loaded! Press N to open the HUD.");
    }
}
