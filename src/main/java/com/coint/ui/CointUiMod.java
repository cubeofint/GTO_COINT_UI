package com.coint.ui;

import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(CointUiMod.MOD_ID)
public class CointUiMod {
    public static final String MOD_ID = "coint_ui";
    public static final Logger LOGGER = LoggerFactory.getLogger("COINT:UI");

    public CointUiMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        com.coint.ui.UiItems.ITEMS.register(modBus);
        com.coint.ui.npc.NpcRegistry.ENTITIES.register(modBus);
        com.coint.ui.network.BpNetwork.register();
        com.coint.ui.network.BpEditorNetwork.register();
        com.coint.ui.network.CaseEditorNetwork.register();
        com.coint.ui.network.NpcNetwork.register();
        com.coint.ui.network.CaseNetwork.register();
        com.coint.ui.network.PollNetwork.register();
        com.coint.ui.network.MetricsNetwork.register();
        com.coint.ui.network.EditorNetwork.register();
        com.coint.economy.CointEconomyMod.init(modBus);
        com.coint.cosmetics.CosmeticMod.init(modBus);
        com.coint.blocks.core.CointBlocksMod.init(modBus);
        com.coint.recipes.CointRecipesMod.init(modBus);
        try {
            for (var data : net.minecraftforge.fml.ModList.get().getAllScanData()) {
                for (var annotation : data.getAnnotations()) {
                    if (annotation.memberName().contains("WorkbenchEmi")) {
                        LOGGER.info("[COINT] scan annotation {}", annotation.memberName());
                    }
                }
            }
        } catch (Throwable t) {
            LOGGER.error("[COINT] scan data probe failed", t);
        }
        LOGGER.info("COINT loaded! Press N to open the HUD.");
    }
}
