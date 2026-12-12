package com.coint.recipes;

import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * GTOCore rebuilds the per-type recipe maps after {@code Data#commonInit}; anything
 * registered before it can be dropped. Re-apply our definitions on server start and
 * on the first server tick so machines always find them.
 */
@Mod.EventBusSubscriber(modid = "coint_ui", bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class CointRecipeEvents {
    private static boolean restoredOnTick;

    private CointRecipeEvents() {}

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        CointMultiblockRecipes.restoreAndReport("server start");
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (restoredOnTick || event.phase != TickEvent.Phase.START) return;
        restoredOnTick = true;
        CointMultiblockRecipes.restoreAndReport("first tick");
    }
}
