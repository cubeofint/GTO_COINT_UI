package com.coint.blocks.drill.client;

import com.coint.blocks.core.CointBlocksMod;
import com.coint.blocks.core.ModBlocks;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Binds the GeckoLib renderer to the electric drill block entity on the client. */
@Mod.EventBusSubscriber(modid = "coint_ui", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ElectricDrillClientSetup {
    private ElectricDrillClientSetup() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        if (!CointBlocksMod.ENABLED) return;
        event.registerBlockEntityRenderer(ModBlocks.ELECTRIC_DRILL_BE.get(), context -> new ElectricDrillRenderer());
    }
}
