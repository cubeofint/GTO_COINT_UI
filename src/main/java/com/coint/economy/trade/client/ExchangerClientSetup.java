package com.coint.economy.trade.client;

import com.coint.economy.trade.TradeRegistry;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Binds the GeckoLib renderer to the Trading Machine Controller block entity. */
@Mod.EventBusSubscriber(modid = "coint_ui", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ExchangerClientSetup {
    private ExchangerClientSetup() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(TradeRegistry.EXCHANGER_BE.get(),
                context -> new ExchangerRenderer());
    }
}
