package com.coint.economy.client;

import com.coint.economy.CointEconomyMod;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Client-only lifecycle hooks: drop cached snapshot/balance on disconnect so a dashboard
 * opened later can never show figures from a different server.
 */
@Mod.EventBusSubscriber(modid = "coint_ui", value = Dist.CLIENT)
public final class EconomyClientEvents {
    private EconomyClientEvents() {}

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientEconomyCache.clear();
    }
}
