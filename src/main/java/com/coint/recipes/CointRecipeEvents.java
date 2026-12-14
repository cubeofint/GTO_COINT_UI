package com.coint.recipes;

import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * GT builds its recipe search index once at startup. We only restore our definitions
 * into the per-type maps before the server starts, and never touch the index later.
 */
@Mod.EventBusSubscriber(modid = "coint_ui", bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class CointRecipeEvents {
    private CointRecipeEvents() {}

    @SubscribeEvent(priority = EventPriority.NORMAL)
    public static void onServerAboutToStart(ServerAboutToStartEvent event) {
        CointMultiblockRecipes.restoreAndReport("server about to start");
    }

    @SubscribeEvent
    public static void onServerTick(net.minecraftforge.event.TickEvent.ServerTickEvent event) {
        if (event.phase == net.minecraftforge.event.TickEvent.Phase.END) {
            CointMultiblockRecipes.periodicDedupe();
        }
    }
}
