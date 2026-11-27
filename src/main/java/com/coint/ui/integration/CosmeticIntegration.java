package com.coint.ui.integration;

import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Installs the Cosmetics access policy when the server starts. */
@Mod.EventBusSubscriber(modid = "coint_ui")
public final class CosmeticIntegration {
    private CosmeticIntegration() {}

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
    }
}
